package com.shoefit.member;

import com.shoefit.common.FixedWindowRateLimiter;
import com.shoefit.photo.PhotoStorage;
import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 게스트 체험 계정 만들기와 치우기.
 *
 * 만들기 제한 두 겹:
 *  - 전체: 최근 1시간에 만든 게스트 수를 DB 에서 센다(굴러가는 창). 예전 누적 카운터는 500번 누르면 재시작 전까지 모두가 막혔다.
 *  - IP 별: 시간당 몇 개. X-Forwarded-For 는 위조할 수 있어 IP 제한은 보조이고, 진짜 상한은 전체 제한이다.
 * 검사와 생성 사이 경합으로 상한을 몇 개 넘지 않게 synchronized 로 묶는다(서버 1대 전제).
 *
 * 치우기: 게스트는 무작위 ID 라 세션이 끝나면 다시 들어올 수 없다. 보관 시간이 지난 게스트와 그 기록을 지워
 * 메모리 DB 가 공격으로 계속 커지지 않게 한다.
 */
@Slf4j
@Service
public class GuestAccountService {

    static final String PREFIX = "guest-";
    private static final int PURGE_BATCH = 50;
    private static final int PURGE_MAX_BATCHES = 20;

    private final MemberService memberService;
    private final MemberRepository memberRepository;
    private final PhotoStorage photoStorage;
    private final EntityManager em;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final int maxPerHour;
    private final int maxPerIpPerHour;
    private final Duration retention;
    private final FixedWindowRateLimiter perIp;

    public GuestAccountService(MemberService memberService, MemberRepository memberRepository, PhotoStorage photoStorage,
                               EntityManager em, TransactionTemplate tx, Clock clock,
                               @Value("${shoefit.guest-login.max-per-hour:60}") int maxPerHour,
                               @Value("${shoefit.guest-login.max-per-ip-per-hour:5}") int maxPerIpPerHour,
                               @Value("${shoefit.guest-login.retention-hours:6}") int retentionHours) {
        this.memberService = memberService;
        this.memberRepository = memberRepository;
        this.photoStorage = photoStorage;
        this.em = em;
        this.tx = tx;
        this.clock = clock;
        this.maxPerHour = maxPerHour;
        this.maxPerIpPerHour = maxPerIpPerHour;
        this.retention = Duration.ofHours(retentionHours);
        this.perIp = new FixedWindowRateLimiter(10_000, clock);
    }

    public synchronized Result create(String clientIp) {
        LocalDateTime since = LocalDateTime.now(clock).minusHours(1);
        if (memberRepository.countByKakaoIdStartingWithAndCreatedAtAfter(PREFIX, since) >= maxPerHour) {
            return Result.capacityFull();
        }
        FixedWindowRateLimiter.Result ip = perIp.tryAcquire(clientIp, maxPerIpPerHour, Duration.ofHours(1));
        if (!ip.allowed()) {
            return Result.tooMany(ip.retryAfterSeconds());
        }
        return Result.ok(memberService.loginWithKakao(PREFIX + UUID.randomUUID(), "체험 사용자"));
    }

    /** 보관 시간이 지난 게스트를 묶음으로 지운다. 한 번에 최대 PURGE_BATCH × PURGE_MAX_BATCHES 명. */
    public int purgeExpired() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minus(retention);
        int total = 0;
        for (int i = 0; i < PURGE_MAX_BATCHES; i++) {
            List<Long> ids = memberRepository.findIdsByKakaoIdPrefixCreatedBefore(PREFIX, cutoff, PageRequest.of(0, PURGE_BATCH));
            if (ids.isEmpty()) break;
            List<String> photoKeys = tx.execute(s -> deleteAll(ids));
            // 파일은 DB 가 커밋된 뒤에 지운다. 실패해도 사진 정리 작업이 오래된 파일을 수정 시각으로 다시 치운다.
            for (String key : photoKeys) {
                try {
                    photoStorage.delete(key);
                } catch (IOException | RuntimeException e) {
                    log.warn("guest photo file delete failed key={}", key, e);
                }
            }
            total += ids.size();
            if (ids.size() < PURGE_BATCH) break;
        }
        return total;
    }

    // 자식 → 부모 순서로 지운다(FK). 큰 IN 목록 대신 서브쿼리로 묶는다.
    private List<String> deleteAll(List<Long> memberIds) {
        String measurements = "select f.id from FootMeasurement f where f.memberId in :ids";
        String recommendations = "select r.id from Recommendation r where r.measurementId in (" + measurements + ")";
        List<String> photoKeys = em.createQuery("select p.storageKey from Photo p where p.memberId in :ids", String.class)
                .setParameter("ids", memberIds).getResultList();
        // 자로 잰 길이는 보정 자료로 남기되 누구 것인지는 끊는다(회원 번호를 0으로).
        bulk("update RulerCheck x set x.memberId = 0 where x.memberId in :ids", memberIds);
        bulk("delete from FitFeedback x where x.recommendationId in (" + recommendations + ")", memberIds);
        bulk("delete from AffiliateClick x where x.recommendationId in (" + recommendations + ") or x.memberId in :ids", memberIds);
        bulk("delete from Recommendation x where x.measurementId in (" + measurements + ")", memberIds);
        bulk("delete from SurveyAnswer x where x.measurementId in (" + measurements + ")", memberIds);
        bulk("delete from Payment x where x.memberId in :ids", memberIds);
        bulk("delete from FootMeasurement x where x.memberId in :ids", memberIds);
        bulk("delete from Photo x where x.memberId in :ids", memberIds);
        bulk("delete from Member x where x.id in :ids", memberIds);
        return photoKeys;
    }

    private void bulk(String jpql, List<Long> ids) {
        em.createQuery(jpql).setParameter("ids", ids).executeUpdate();
    }

    public record Result(Member member, boolean full, long retryAfterSeconds) {
        static Result ok(Member m) { return new Result(m, false, 0); }
        static Result capacityFull() { return new Result(null, true, 3600); }
        static Result tooMany(long retryAfter) { return new Result(null, false, retryAfter); }
    }
}
