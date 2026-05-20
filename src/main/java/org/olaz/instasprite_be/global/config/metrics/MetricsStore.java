package org.olaz.instasprite_be.global.config.metrics;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * In-memory metrics store that aggregates HTTP request data for the admin dashboard.
 * <p>
 * Uses lock-free concurrent data structures so recording from filter threads
 * is cheap and non-blocking.
 */
@Slf4j
@Component
public class MetricsStore {

    private static final int MAX_RECENT_REQUESTS = 100_000;
    private static final int MAX_ENDPOINT_DURATIONS = 200;
    private static final long ONE_HOUR_MS = 3_600_000L;
    private static final Pattern NUMERIC_SEGMENT = Pattern.compile("\\d+");

    // ── core counters ───────────────────────────────────────────────────
    private final ConcurrentLinkedDeque<RequestRecord> recentRequests = new ConcurrentLinkedDeque<>();
    private final AtomicLong totalRequests = new AtomicLong();
    private final AtomicLong totalErrors = new AtomicLong();
    private final LongAdder totalDurationMs = new LongAdder();

    // ── per-endpoint stats ──────────────────────────────────────────────
    private final ConcurrentHashMap<String, EndpointStats> endpointStats = new ConcurrentHashMap<>();

    // ── active-user tracking ────────────────────────────────────────────
    private final ConcurrentHashMap<Long, Long> activeUsers = new ConcurrentHashMap<>();

    // ── status-code distribution ────────────────────────────────────────
    private final ConcurrentHashMap<Integer, LongAdder> statusCodeCounts = new ConcurrentHashMap<>();

    @Getter
    private final long startupTimestamp = System.currentTimeMillis();

    // ── public API ──────────────────────────────────────────────────────

    /**
     * Record a completed request. Called from {@link RequestMetricsFilter}.
     */
    public void record(RequestRecord r) {
        // normalise URI: /api/v1/posts/42 → /api/v1/posts/{id}
        String normalizedUri = normalizeUri(r.uri());
        RequestRecord normalized = new RequestRecord(
                r.timestamp(), r.method(), normalizedUri,
                r.status(), r.durationMs(), r.memberId(), r.clientIp()
        );

        // ring-buffer: keep at most MAX_RECENT_REQUESTS
        recentRequests.addFirst(normalized);
        while (recentRequests.size() > MAX_RECENT_REQUESTS) {
            recentRequests.pollLast();
        }

        totalRequests.incrementAndGet();
        totalDurationMs.add(normalized.durationMs());

        if (normalized.status() >= 400) {
            totalErrors.incrementAndGet();
        }

        // per-endpoint
        String key = normalized.method() + " " + normalized.uri();
        endpointStats.computeIfAbsent(key, k -> new EndpointStats())
                .record(normalized.durationMs());

        // active users
        if (normalized.memberId() != null) {
            activeUsers.put(normalized.memberId(), normalized.timestamp());
        }

        // status code distribution
        statusCodeCounts.computeIfAbsent(normalized.status(), k -> new LongAdder())
                .increment();
    }

    public long getUptimeSeconds() {
        return (System.currentTimeMillis() - startupTimestamp) / 1_000;
    }

    public long getTotalRequests() {
        return totalRequests.get();
    }

    public long getTotalErrors() {
        return totalErrors.get();
    }

    public double getAverageLatencyMs() {
        long count = totalRequests.get();
        return count == 0 ? 0.0 : (double) totalDurationMs.sum() / count;
    }

    public long getActiveUserCount(int windowMinutes) {
        long cutoff = System.currentTimeMillis() - (long) windowMinutes * 60_000;
        return activeUsers.values().stream().filter(ts -> ts > cutoff).count();
    }

    public Map<Long, Long> getActiveUsers(int windowMinutes) {
        long cutoff = System.currentTimeMillis() - (long) windowMinutes * 60_000;
        return activeUsers.entrySet().stream()
                .filter(e -> e.getValue() > cutoff)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public List<RequestRecord> getRecentRequests(int limit) {
        List<RequestRecord> result = new ArrayList<>(Math.min(limit, recentRequests.size()));
        int count = 0;
        for (RequestRecord r : recentRequests) {
            if (count++ >= limit) break;
            result.add(r);
        }
        return Collections.unmodifiableList(result);
    }

    public Map<String, EndpointStatsSnapshot> getEndpointStatsSnapshot() {
        Map<String, EndpointStatsSnapshot> snapshot = new HashMap<>();
        endpointStats.forEach((key, stats) -> snapshot.put(key, stats.snapshot()));
        return Collections.unmodifiableMap(snapshot);
    }

    public Map<Integer, Long> getStatusCodeCounts() {
        Map<Integer, Long> snapshot = new HashMap<>();
        statusCodeCounts.forEach((code, adder) -> snapshot.put(code, adder.sum()));
        return Collections.unmodifiableMap(snapshot);
    }

    // ── scheduled cleanup ───────────────────────────────────────────────

    @Scheduled(fixedRate = 60_000)
    void cleanup() {
        long cutoff = System.currentTimeMillis() - ONE_HOUR_MS;

        // remove old recent-request entries
        int removedRequests = 0;
        while (true) {
            RequestRecord last = recentRequests.peekLast();
            if (last == null || last.timestamp() > cutoff) break;
            recentRequests.pollLast();
            removedRequests++;
        }

        // remove stale active-user entries
        int removedUsers = 0;
        var it = activeUsers.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue() <= cutoff) {
                it.remove();
                removedUsers++;
            }
        }

        if (removedRequests > 0 || removedUsers > 0) {
            log.debug("Metrics cleanup: removed {} request(s), {} stale user(s)", removedRequests, removedUsers);
        }
    }

    // ── helpers ──────────────────────────────────────────────────────────

    private static String normalizeUri(String uri) {
        if (uri == null) return "/";
        String[] segments = uri.split("/");
        for (int i = 0; i < segments.length; i++) {
            if (NUMERIC_SEGMENT.matcher(segments[i]).matches()) {
                segments[i] = "{id}";
            }
        }
        return String.join("/", segments);
    }

    // ── inner types ─────────────────────────────────────────────────────

    /**
     * Snapshot record returned by {@link #getEndpointStatsSnapshot()}.
     */
    public record EndpointStatsSnapshot(
            long callCount,
            double avgLatencyMs,
            long p95LatencyMs,
            long maxLatencyMs
    ) {
    }

    /**
     * Per-endpoint statistics with a small ring buffer for percentile calculation.
     */
    static class EndpointStats {
        private final AtomicLong callCount = new AtomicLong();
        private final LongAdder totalDurationMs = new LongAdder();
        private final AtomicLong maxDurationMs = new AtomicLong();
        private final ConcurrentLinkedDeque<Long> recentDurations = new ConcurrentLinkedDeque<>();

        void record(long durationMs) {
            callCount.incrementAndGet();
            totalDurationMs.add(durationMs);

            // CAS loop to update max
            long currentMax;
            do {
                currentMax = maxDurationMs.get();
                if (durationMs <= currentMax) break;
            } while (!maxDurationMs.compareAndSet(currentMax, durationMs));

            // ring buffer for p95
            recentDurations.addFirst(durationMs);
            while (recentDurations.size() > MAX_ENDPOINT_DURATIONS) {
                recentDurations.pollLast();
            }
        }

        EndpointStatsSnapshot snapshot() {
            long count = callCount.get();
            double avg = count == 0 ? 0.0 : (double) totalDurationMs.sum() / count;
            long p95 = calculateP95();
            return new EndpointStatsSnapshot(count, avg, p95, maxDurationMs.get());
        }

        private long calculateP95() {
            List<Long> sorted = new ArrayList<>(recentDurations);
            if (sorted.isEmpty()) return 0;
            Collections.sort(sorted);
            int index = (int) Math.ceil(sorted.size() * 0.95) - 1;
            return sorted.get(Math.max(0, index));
        }
    }
}
