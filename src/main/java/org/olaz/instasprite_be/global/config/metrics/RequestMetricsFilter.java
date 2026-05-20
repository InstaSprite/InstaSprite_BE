package org.olaz.instasprite_be.global.config.metrics;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.olaz.instasprite_be.global.util.ClientIpUtil;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Servlet filter that captures request metrics (timing, status, user, IP)
 * and feeds them into {@link MetricsStore}.
 * <p>
 * Runs very early in the filter chain ({@code HIGHEST_PRECEDENCE + 10})
 * and uses plain {@link Filter} (not {@code OncePerRequestFilter}) to
 * avoid ordering issues with Spring Security's filter chain.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestMetricsFilter implements Filter {

    private final MetricsStore metricsStore;

    @Override
    public void doFilter(ServletRequest servletRequest,
                         ServletResponse servletResponse,
                         FilterChain chain) throws IOException, ServletException {

        if (!(servletRequest instanceof HttpServletRequest request)
                || !(servletResponse instanceof HttpServletResponse response)) {
            chain.doFilter(servletRequest, servletResponse);
            return;
        }

        String uri = request.getRequestURI();

        // skip admin dashboard, actuator, and API-docs / swagger paths
        if (uri.startsWith("/admin/")
                || uri.startsWith("/actuator/")
                || uri.startsWith("/v3/api-docs")
                || uri.startsWith("/swagger")) {
            chain.doFilter(request, response);
            return;
        }

        long startTime = System.currentTimeMillis();
        try {
            chain.doFilter(request, response);
        } finally {
            long durationMs = System.currentTimeMillis() - startTime;
            try {
                Long memberId = extractMemberId();
                String clientIp = ClientIpUtil.getClientIp(request);

                RequestRecord record = new RequestRecord(
                        System.currentTimeMillis(),
                        request.getMethod(),
                        uri,
                        response.getStatus(),
                        durationMs,
                        memberId,
                        clientIp
                );
                metricsStore.record(record);
            } catch (Exception e) {
                log.warn("Failed to record request metrics for {} {}: {}",
                        request.getMethod(), uri, e.getMessage());
            }
        }
    }

    /**
     * Extracts the authenticated member ID from the security context.
     *
     * @return member ID as {@link Long}, or {@code null} for anonymous / unauthenticated requests
     */
    private static Long extractMemberId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        String name = auth.getName();
        if (name == null || "anonymousUser".equals(name)) {
            return null;
        }
        try {
            return Long.parseLong(name);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
