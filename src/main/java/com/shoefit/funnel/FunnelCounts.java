package com.shoefit.funnel;

import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 첫 화면 열기 → 체험 시작 → 추천 결과 → 구매처 버튼을 날짜와 들어온 곳별 합계로만 센다(뽀모퀘스트 TrialCounts 와 같은 방식).
 * 누가 했는지는 저장하지 않는다. 체험 기록이 6시간 뒤 지워져도 합계는 남는다.
 *
 * - 메모리에 모았다가 10분마다 한 번에 쓴다. 누를 때마다 쓰면 쉬는 Neon DB 를 계속 깨운다. 꺼질 때도 쓴다.
 *   서버가 갑자기 죽으면 많아야 10분치가 빠진다.
 * - 배포 중에 서버 두 대가 같이 돌아도 "더하기, 없으면 넣기, 그새 생겼으면 다시 더하기"라 합계가 덮이지 않는다.
 * - 시작·결과·구매는 한 번 들어온 사람(세션)당 한 번만 센다. 방문은 로그인 전이라 누구나 부풀릴 수 있어 참고만 한다.
 */
@Slf4j
@Component
public class FunnelCounts {

    static final long FLUSH_MS = 10 * 60 * 1000L;

    /** VISIT 첫 화면 열기, START 체험 시작, RESULT 추천 결과를 받음, BUY 구매처 버튼 누름(구매가 아니다). */
    public enum Step { VISIT, START, RESULT, BUY }

    /** 홍보 글마다 붙이는 이름(?from=insta). 여기 없는 이름은 other 로 합쳐 표가 끝없이 커지지 않게 한다. */
    static final Set<String> CHANNELS = Set.of("insta", "shorts", "threads", "tistory", "okky", "linkedin", "dreamboat",
            "vibeshelf", "sidedock", "ruliweb", "geeknews", "clien", "reddit", "producthunt", "discord", "onestore", "daangn");
    static final String NONE = "none", OTHER = "other";
    private static final String FROM_ATTR = "funnel.from", DONE_ATTR = "funnel.done.";

    record Key(LocalDate day, String channel, Step step) {}

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final boolean enabled;
    private final Object lock = new Object();
    private Map<Key, Long> pending = new HashMap<>();

    public FunnelCounts(JdbcTemplate jdbc, Clock clock, @Value("${shoefit.funnel-count.enabled:true}") boolean enabled) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.enabled = enabled;
    }

    static String channel(String from) {
        if (from == null || from.isBlank()) return NONE;
        return CHANNELS.contains(from) ? from : OTHER;
    }

    public void visit(String from) {
        add(Step.VISIT, channel(from));
    }

    /** 체험을 시작한 곳을 세션에 적어 두고, 뒤 단계도 같은 곳으로 센다. */
    public void start(HttpSession session, String from) {
        session.setAttribute(FROM_ATTR, channel(from));
        once(session, Step.START);
    }

    /** 세션당 단계마다 한 번만 센다. 세션이 없으면(구매 링크를 새 창에서 따로 연 경우 등) 세지 않는다. */
    public void once(HttpSession session, Step step) {
        if (session == null || session.getAttribute(DONE_ATTR + step) != null) return;
        session.setAttribute(DONE_ATTR + step, Boolean.TRUE);
        add(step, session.getAttribute(FROM_ATTR) instanceof String s ? s : NONE);
    }

    private void add(Step step, String channel) {
        if (enabled) plus(new Key(LocalDate.now(clock), channel, step), 1);
    }

    private void plus(Key key, long n) {
        synchronized (lock) { pending.merge(key, n, Long::sum); }
    }

    @Scheduled(fixedDelay = FLUSH_MS, initialDelay = FLUSH_MS)
    @PreDestroy
    public void flush() {
        Map<Key, Long> batch;
        synchronized (lock) {
            if (pending.isEmpty()) return;   // 센 것이 없으면 DB 를 깨우지 않는다
            batch = pending;
            pending = new HashMap<>();
        }
        int failed = 0;
        for (var e : batch.entrySet()) {
            try {
                write(e.getKey(), e.getValue());
            } catch (DataAccessException ex) {
                plus(e.getKey(), e.getValue());   // 다음 차례에 다시 쓴다
                failed++;
            }
        }
        if (failed > 0) log.warn("funnel count write failed rows={}, will retry", failed);
    }

    private void write(Key k, long n) {
        if (increase(k, n) > 0) return;
        try {
            jdbc.update("INSERT INTO funnel_count (counted_on, channel, step, total) VALUES (?, ?, ?, ?)",
                    k.day(), k.channel(), k.step().name(), n);
        } catch (DuplicateKeyException e) {
            increase(k, n);   // 다른 서버가 그새 넣었다
        }
    }

    private int increase(Key k, long n) {
        return jdbc.update("UPDATE funnel_count SET total = total + ? WHERE counted_on = ? AND channel = ? AND step = ?",
                n, k.day(), k.channel(), k.step().name());
    }
}
