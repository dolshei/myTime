package com.mytime.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mytime.common.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class AuthRateLimiterTest {

    private Instant now = Instant.parse("2026-12-30T03:00:00Z");
    private final AuthRateLimiter limiter = new AuthRateLimiter(new Clock() {
        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    });

    @Test
    void 한도를_넘으면_막고_시간이_지나면_푼다() {
        for (int i = 0; i < AuthRateLimiter.LIMIT; i++) {
            call("203.0.113.7");
        }
        assertThatThrownBy(() -> call("203.0.113.7")).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.status().value()).isEqualTo(429));
        call("203.0.113.8");

        now = now.plus(Duration.ofMinutes(9));
        limiter.forgetOld();
        assertThatThrownBy(() -> call("203.0.113.7")).isInstanceOf(ApiException.class);
        now = now.plus(Duration.ofMinutes(1));
        call("203.0.113.7");
    }

    @Test
    void 같은_회선의_IPv6는_하나로_센다() {
        assertThat(AuthRateLimiter.keyOf("2001:db8:1:2::1")).isEqualTo(AuthRateLimiter.keyOf("2001:db8:1:2:ffff::9"));
        assertThat(AuthRateLimiter.keyOf("2001:db8:1:2::1")).isNotEqualTo(AuthRateLimiter.keyOf("2001:db8:1:3::1"));
    }

    private void call(String address) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setRemoteAddr(address);
        limiter.preHandle(request, new MockHttpServletResponse(), this);
    }
}
