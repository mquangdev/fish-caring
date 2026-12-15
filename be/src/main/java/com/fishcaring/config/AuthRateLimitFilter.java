package com.fishcaring.config;

import com.fishcaring.dto.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Basic brute-force protection: at most {@code maxAttempts} calls to register, login or the password reset routes per client
 * address and route within a fixed window; the next call gets 429 until the window ends. Counters live
 * in memory (one app instance), so a restart clears them. Not a Spring bean on purpose: the security
 * chain adds it once, a bean would also be registered as a second servlet filter.
 */
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_TRACKED_KEYS = 50_000;
    private static final Set<String> RATE_LIMITED_PATHS = Set.of("/api/auth/login", "/api/auth/register",
            "/api/auth/forgot-password", "/api/auth/reset-password");

    private final ObjectMapper objectMapper;
    private final int maxAttempts;
    private final long windowNanos;
    /** Monotonic time source (a rate limit is not business time, so it does not use the app Clock). */
    private final LongSupplier nanoTime;
    private final Map<String, Window> windows = new HashMap<>();

    public AuthRateLimitFilter(ObjectMapper objectMapper, int maxAttempts, Duration window, LongSupplier nanoTime) {
        this.objectMapper = objectMapper;
        this.maxAttempts = maxAttempts;
        this.windowNanos = window.toNanos();
        this.nanoTime = nanoTime;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        boolean authRoute = RATE_LIMITED_PATHS.contains(path);
        return !(authRoute && HttpMethod.POST.matches(request.getMethod()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long retryAfterSeconds = consume(request.getRemoteAddr() + "|" + request.getRequestURI());
        if (retryAfterSeconds > 0) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(objectMapper.writeValueAsString(
                    ApiError.of("TOO_MANY_REQUESTS", "Too many attempts. Try again later")));
            return;
        }
        chain.doFilter(request, response);
    }

    /** Counts one attempt for the key. Returns 0 when allowed, else the seconds until the window ends. */
    private synchronized long consume(String key) {
        long now = nanoTime.getAsLong();
        if (windows.size() >= MAX_TRACKED_KEYS) {
            windows.values().removeIf(w -> now - w.startedAt >= windowNanos);
            if (windows.size() >= MAX_TRACKED_KEYS) {
                windows.clear(); // never let the map grow without bound
            }
        }
        Window window = windows.get(key);
        if (window == null || now - window.startedAt >= windowNanos) {
            window = new Window(now);
            windows.put(key, window);
        }
        if (window.count >= maxAttempts) {
            long remaining = windowNanos - (now - window.startedAt);
            return Math.max(1, Duration.ofNanos(remaining).plusSeconds(1).toSeconds());
        }
        window.count++;
        return 0;
    }

    private static final class Window {
        private final long startedAt;
        private int count;

        private Window(long startedAt) {
            this.startedAt = startedAt;
        }
    }
}
