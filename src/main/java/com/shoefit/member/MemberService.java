package com.shoefit.member;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 카카오 로그인 시 회원을 찾거나 만든다.
 *
 * 동시성: 같은 사용자가 로그인 버튼을 연타하면 두 요청이 동시에 "없음"을 보고 INSERT 할 수 있다.
 * kakao_id UNIQUE 제약이 두 번째 INSERT 를 막고, 그때 다시 조회해서 기존 회원을 돌려준다.
 * INSERT 실패는 별도 트랜잭션(TransactionTemplate)에서 일어나므로 바깥 트랜잭션이 rollback-only 로 오염되지 않는다.
 */
@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public Member loginWithKakao(String kakaoId, String nickname) {
        return memberRepository.findByKakaoId(kakaoId)
                .map(existing -> updateNickname(existing.getId(), nickname))
                .orElseGet(() -> createOrFetch(kakaoId, nickname));
    }

    private Member createOrFetch(String kakaoId, String nickname) {
        try {
            return transactionTemplate.execute(status ->
                    memberRepository.saveAndFlush(Member.ofKakao(kakaoId, safeNickname(nickname), LocalDateTime.now(clock))));
        } catch (DataIntegrityViolationException duplicate) {
            return memberRepository.findByKakaoId(kakaoId).orElseThrow(() -> duplicate);
        }
    }

    // 내부 호출이라 @Transactional 프록시가 적용되지 않는다. 그래서 TransactionTemplate 으로 경계를 직접 연다.
    private Member updateNickname(Long memberId, String nickname) {
        return transactionTemplate.execute(status -> {
            Member member = memberRepository.findById(memberId).orElseThrow();
            member.updateNickname(nickname);
            return member;
        });
    }

    @Transactional(readOnly = true)
    public Member get(Long memberId) {
        return memberRepository.findById(memberId)
                .filter(m -> !m.isDeleted())
                .orElseThrow(() -> new IllegalStateException("member not found: " + memberId));
    }

    private static String safeNickname(String nickname) {
        if (nickname == null || nickname.isBlank()) return "러너";
        return nickname.length() > Member.NICKNAME_MAX ? nickname.substring(0, Member.NICKNAME_MAX) : nickname;
    }
}
