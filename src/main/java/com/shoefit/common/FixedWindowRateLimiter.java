package com.shoefit.common;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 키(IP, 회원 id 등)별 고정 창 카운터. 외부 저장소 없이 서버 1대 메모리에서만 센다(재시작하면 초기화).
 *
 * 메모리 상한: 키 수가 maxKeys 에 닿으면 만료된 창을 비우고(최대 초당 1번), 그래도 가득하면 새 키는 거절한다.
 * 위조한 IP 를 무한히 바꿔 보내도 맵이 커지지 않게 하려는 것이다(이때는 새 손님이 잠깐 막히는 쪽을 택한다).
 */
public final class FixedWindowRateLimiter {

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final int maxKeys;
    private final Clock clock;
    private final AtomicLong lastSweepMillis = new AtomicLong();

    public FixedWindowRateLimiter(int maxKeys, Clock clock) {
        this.maxKeys = maxKeys;
        this.clock = clock;
    }

    /** limit 번까지 허용. 넘으면 거절과 함께 창이 끝날 때까지 남은 초를 준다. */
    public Result tryAcquire(String key, int limit, Duration window) {
        long now = clock.millis();
        long length = window.toMillis();
        Window w = windows.get(key);
        if (w == null) {
            if (windows.size() >= maxKeys && !sweep(now)) {
                return Result.denied(Math.max(1, length / 1000));
            }
            w = windows.computeIfAbsent(key, k -> new Window(now));
        }
        return w.acquire(now, limit, length);
    }

    int size() {
        return windows.size();
    }

    // 맵이 가득할 때만, 그리고 초당 한 번만 전체를 훑는다(공격 중 매 요청 O(n) 순회 방지).
    private boolean sweep(long now) {
        long last = lastSweepMillis.get();
        if (now - last >= 1000 && lastSweepMillis.compareAndSet(last, now)) {
            windows.entrySet().removeIf(e -> e.getValue().expired(now));
        }
        return windows.size() < maxKeys;
    }

    public record Result(boolean allowed, long retryAfterSeconds) {
        public static final Result ALLOWED = new Result(true, 0);

        static Result denied(long retryAfterSeconds) {
            return new Result(false, retryAfterSeconds);
        }
    }

    private static final class Window {
        private long start;
        private long length;
        private int count;

        Window(long start) {
            this.start = start;
        }

        synchronized Result acquire(long now, int limit, long length) {
            if (now - start >= length) {
                start = now;
                count = 0;
            }
            this.length = length;
            if (count >= limit) {
                long remainingMs = start + length - now;
                return Result.denied(Math.max(1, (remainingMs + 999) / 1000));
            }
            count++;
            return Result.ALLOWED;
        }

        synchronized boolean expired(long now) {
            return now - start >= length;
        }
    }
}
