package org.olaz.instasprite_be.global.config.metrics;

/**
 * Immutable record capturing a single HTTP request's metadata for metrics tracking.
 *
 * @param timestamp  epoch millis when the request completed
 * @param method     HTTP method (GET, POST, …)
 * @param uri        request URI with numeric segments normalized to {id}
 * @param status     HTTP response status code
 * @param durationMs time taken to process the request in milliseconds
 * @param memberId   authenticated member ID, or {@code null} for anonymous requests
 * @param clientIp   client IP address resolved via X-Forwarded-For / X-Real-IP / remoteAddr
 */
public record RequestRecord(
        long timestamp,
        String method,
        String uri,
        int status,
        long durationMs,
        Long memberId,
        String clientIp
) {
}
