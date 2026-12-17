package com.shoefit.member;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class MemberServiceConcurrencyTest {

    @Autowired MemberService memberService;
    @Autowired MemberRepository memberRepository;

    @Test
    void 같은_카카오_계정으로_동시에_로그인해도_회원은_하나만_생긴다() throws Exception {
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Long>> results = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return memberService.loginWithKakao("kakao-race-1", "동시로그인").getId();
            }));
        }
        ready.await();
        go.countDown();

        List<Long> ids = new ArrayList<>();
        for (Future<Long> f : results) ids.add(f.get(10, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(ids).allMatch(id -> id.equals(ids.get(0)));
        assertThat(memberRepository.findAll().stream()
                .filter(m -> m.getKakaoId().equals("kakao-race-1"))).hasSize(1);
    }

    @Test
    void 다시_로그인하면_닉네임이_갱신된다() {
        Long id = memberService.loginWithKakao("kakao-nick", "처음").getId();
        memberService.loginWithKakao("kakao-nick", "바뀐닉");
        assertThat(memberService.get(id).getNickname()).isEqualTo("바뀐닉");
    }

    @Test
    void 다시_로그인할_때_닉네임이_50자를_넘어도_잘라서_저장한다() {
        Long id = memberService.loginWithKakao("kakao-long-nick", "짧은닉").getId();
        memberService.loginWithKakao("kakao-long-nick", "가".repeat(80));
        assertThat(memberService.get(id).getNickname()).hasSize(50);
    }
}
