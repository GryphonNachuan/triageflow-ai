package com.triageflow.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitGuardTest {

    @Test
    void enforcesPerIpHourlyLimit() {
        RateLimitGuard guard = new RateLimitGuard(2, 50);
        assertThat(guard.tryAcquire("10.0.0.1").allowed()).isTrue();
        assertThat(guard.tryAcquire("10.0.0.1").allowed()).isTrue();
        assertThat(guard.tryAcquire("10.0.0.1").allowed()).isFalse();
        // Different IP still allowed
        assertThat(guard.tryAcquire("10.0.0.2").allowed()).isTrue();
    }

    @Test
    void enforcesGlobalDailyQuota() {
        RateLimitGuard guard = new RateLimitGuard(5, 2);
        assertThat(guard.tryAcquire("10.0.0.1").allowed()).isTrue();
        assertThat(guard.tryAcquire("10.0.0.2").allowed()).isTrue();
        assertThat(guard.tryAcquire("10.0.0.3").allowed()).isFalse();
    }
}
