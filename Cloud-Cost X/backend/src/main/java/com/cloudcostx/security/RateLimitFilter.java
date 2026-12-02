package com.cloudcostx.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private final int maxRequests;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(@Value("${app.rate-limit.max-requests-per-minute}") int maxRequests) {
        this.maxRequests = maxRequests;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!path.startsWith("/auth/")) {
            String key = request.getRemoteAddr();
            long now = Instant.now().getEpochSecond();
            windows.compute(key, (k, w) -> {
                if (w == null || now - w.start >= 60) return new Window(now, 1);
                w.count++;
                return w;
            });
            Window window = windows.get(key);
            if (window != null && window.count > maxRequests) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setHeader("Retry-After", String.valueOf(60 - (now - window.start)));
                response.setContentType("application/json");
                response.getWriter().write("{\"message\":\"Rate limit exceeded\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static class Window {
        final long start;
        int count;
        Window(long start, int count) { this.start = start; this.count = count; }
    }
}
