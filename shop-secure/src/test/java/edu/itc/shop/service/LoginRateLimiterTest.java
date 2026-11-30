package edu.itc.shop.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LoginRateLimiterTest {

    @Test
    void limitsOneAddressAcrossDifferentUsernames() {
        LoginRateLimiter limiter = limiter();
        for (int i = 0; i < 5; i++) assertThat(limiter.retryAfter("127.0.0.1", "customer" + i)).isZero();
        assertThat(limiter.retryAfter("127.0.0.1", "newcustomer")).isEqualTo(60);
        assertThat(limiter.retryAfter("127.0.0.2", "newcustomer")).isZero();
    }

    @Test
    void limitsOneUsernameAcrossDifferentAddresses() {
        LoginRateLimiter limiter = limiter();
        for (int i = 1; i <= 5; i++) assertThat(limiter.retryAfter("127.0.0." + i, "alice")).isZero();
        assertThat(limiter.retryAfter("127.0.0.6", "ALICE")).isEqualTo(60);
        assertThat(limiter.retryAfter("127.0.0.6", "bob")).isZero();
    }

    private static LoginRateLimiter limiter() {
        return new LoginRateLimiter(Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));
    }
}
