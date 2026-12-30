package com.neusoft.his.ai.ratelimit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiRateLimiterTest {

    @Test
    void limitsPerClientWithinWindow() {
        AiRateLimiter limiter = new AiRateLimiter(3, 60_000L);
        assertThat(limiter.tryAcquire("ip-a")).isTrue();
        assertThat(limiter.tryAcquire("ip-a")).isTrue();
        assertThat(limiter.tryAcquire("ip-a")).isTrue();
        assertThat(limiter.tryAcquire("ip-a")).isFalse();
        assertThat(limiter.tryAcquire("ip-b")).isTrue();
        limiter.reset();
        assertThat(limiter.tryAcquire("ip-a")).isTrue();
    }

    @Test
    void windowExpiresAndNonPositiveLimitDisablesLimiting() throws Exception {
        AiRateLimiter limiter = new AiRateLimiter(1, 40L);
        assertThat(limiter.tryAcquire("k")).isTrue();
        assertThat(limiter.tryAcquire("k")).isFalse();
        Thread.sleep(70L);
        assertThat(limiter.tryAcquire("k")).isTrue();

        AiRateLimiter unlimited = new AiRateLimiter(0, 60_000L);
        for (int i = 0; i < 50; i++) {
            assertThat(unlimited.tryAcquire("k")).isTrue();
        }
    }

    @Test
    void expiredClientBucketsAreCleanedUpToBoundMemory() throws Exception {
        AiRateLimiter limiter = new AiRateLimiter(2, 30L);
        assertThat(limiter.tryAcquire("old-client")).isTrue();
        Thread.sleep(50L);
        // 连续 256 次请求触发周期清理；旧客户端桶应被移除，不会无限累积。
        for (int i = 0; i < 256; i++) {
            assertThat(limiter.tryAcquire("client-" + i)).isTrue();
        }
        assertThat(limiter.trackedClientCount()).isLessThanOrEqualTo(256);
        assertThat(limiter.tryAcquire("old-client")).isTrue();
    }
}
