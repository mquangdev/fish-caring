package com.fishcaring.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class AuthRateLimitFilterTest {

    private final AtomicLong nanos = new AtomicLong();
    private final AuthRateLimitFilter filter =
            new AuthRateLimitFilter(JsonMapper.builder().build(), 3, Duration.ofMinutes(15), nanos::get);

    private MockHttpServletResponse call(String method, String path, String ip) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void allowsUpToTheLimitThenAnswers429WithRetryAfter() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertThat(call("POST", "/api/auth/login", "1.1.1.1").getStatus()).isEqualTo(200);
        }
        MockHttpServletResponse blocked = call("POST", "/api/auth/login", "1.1.1.1");
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isEqualTo("901");
        assertThat(blocked.getContentAsString()).contains("TOO_MANY_REQUESTS");
    }

    @Test
    void countsEachClientAddressAndEachRouteSeparately() throws Exception {
        for (int i = 0; i < 3; i++) {
            call("POST", "/api/auth/login", "1.1.1.1");
        }
        assertThat(call("POST", "/api/auth/login", "2.2.2.2").getStatus()).isEqualTo(200);
        assertThat(call("POST", "/api/auth/register", "1.1.1.1").getStatus()).isEqualTo(200);
    }

    @Test
    void allowsAgainWhenTheWindowHasEnded() throws Exception {
        for (int i = 0; i < 4; i++) {
            call("POST", "/api/auth/login", "1.1.1.1");
        }
        nanos.addAndGet(Duration.ofMinutes(15).toNanos());
        assertThat(call("POST", "/api/auth/login", "1.1.1.1").getStatus()).isEqualTo(200);
    }

    @Test
    void ignoresOtherRoutesAndMethods() throws Exception {
        for (int i = 0; i < 10; i++) {
            assertThat(call("GET", "/api/auth/login", "1.1.1.1").getStatus()).isEqualTo(200);
            assertThat(call("POST", "/api/tanks", "1.1.1.1").getStatus()).isEqualTo(200);
        }
    }

    @Test
    void limitsThePasswordResetRoutesToo() throws Exception {
        for (String path : new String[] {"/api/auth/forgot-password", "/api/auth/reset-password"}) {
            for (int i = 0; i < 3; i++) {
                assertThat(call("POST", path, "3.3.3.3").getStatus()).isEqualTo(200);
            }
            assertThat(call("POST", path, "3.3.3.3").getStatus()).isEqualTo(429);
        }
    }
}
