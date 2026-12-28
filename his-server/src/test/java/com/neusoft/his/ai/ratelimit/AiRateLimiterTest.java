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
}
