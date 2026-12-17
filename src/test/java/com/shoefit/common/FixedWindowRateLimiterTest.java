package com.shoefit.common;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class FixedWindowRateLimiterTest {

    /** 테스트에서 시간을 앞으로 돌리기 위한 시계. */
    static class MovableClock extends Clock {
        Instant now = Instant.parse("2026-12-17T00:00:00Z");
        void plus(Duration d) { now = now.plus(d); }
        @Override public ZoneId getZone() { return ZoneId.of("Asia/Seoul"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    final MovableClock clock = new MovableClock();

    @Test
    void 창_안에서는_한도까지만_되고_창이_지나면_다시_된다() {
        var limiter = new FixedWindowRateLimiter(100, clock);
        for (int i = 0; i < 3; i++) assertThat(limiter.tryAcquire("a", 3, Duration.ofMinutes(1)).allowed()).isTrue();
        var denied = limiter.tryAcquire("a", 3, Duration.ofMinutes(1));
        assertThat(denied.allowed()).isFalse();
        assertThat(denied.retryAfterSeconds()).isBetween(1L, 60L);
        assertThat(limiter.tryAcquire("b", 3, Duration.ofMinutes(1)).allowed()).isTrue();

        clock.plus(Duration.ofSeconds(61));
        assertThat(limiter.tryAcquire("a", 3, Duration.ofMinutes(1)).allowed()).isTrue();
    }

    @Test
    void 키가_가득_차면_새_키는_거절하고_만료된_키를_치우면_다시_받는다() {
        var limiter = new FixedWindowRateLimiter(2, clock);
        assertThat(limiter.tryAcquire("a", 10, Duration.ofMinutes(1)).allowed()).isTrue();
        assertThat(limiter.tryAcquire("b", 10, Duration.ofMinutes(1)).allowed()).isTrue();
        assertThat(limiter.tryAcquire("c", 10, Duration.ofMinutes(1)).allowed()).isFalse();
        assertThat(limiter.size()).isEqualTo(2);

        clock.plus(Duration.ofMinutes(2));
        assertThat(limiter.tryAcquire("c", 10, Duration.ofMinutes(1)).allowed()).isTrue();
        assertThat(limiter.size()).isEqualTo(1);
    }
}
