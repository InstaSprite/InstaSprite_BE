package org.olaz.instasprite_be.global.controller;

import static org.olaz.instasprite_be.global.result.ResultCode.*;

import java.lang.management.ManagementFactory;
import java.sql.Connection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import org.olaz.instasprite_be.global.config.metrics.MetricsStore;
import org.olaz.instasprite_be.global.config.metrics.RequestRecord;
import org.olaz.instasprite_be.global.controller.dto.ActiveUserDto;
import org.olaz.instasprite_be.global.controller.dto.DashboardOverviewDto;
import org.olaz.instasprite_be.global.controller.dto.EndpointStatsDto;
import org.olaz.instasprite_be.global.controller.dto.InfraHealthDto;
import org.olaz.instasprite_be.global.controller.dto.JvmMetricsDto;
import org.olaz.instasprite_be.global.controller.dto.RecentRequestDto;
import org.olaz.instasprite_be.global.controller.dto.TimeseriesBucketDto;
import org.olaz.instasprite_be.global.result.ResultResponse;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Tag(name = "Admin Dashboard API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/dashboard")
public class AdminDashboardController {

	private final MetricsStore metricsStore;
	private final MemberRepository memberRepository;
	private final DataSource dataSource;

	@Autowired(required = false)
	private RedisTemplate<String, Object> redisTemplate;

	@Operation(summary = "Get dashboard overview with server status, request stats, and JVM metrics")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "AD001 - Retrieved dashboard overview.")
	})
	@GetMapping("/overview")
	public ResponseEntity<ResultResponse> getOverview() {
		long totalRequests = metricsStore.getTotalRequests();
		long totalErrors = metricsStore.getTotalErrors();
		double errorRate = totalRequests > 0 ? (totalErrors * 100.0 / totalRequests) : 0.0;

		Runtime runtime = Runtime.getRuntime();
		long heapUsed = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
		long heapMax = runtime.maxMemory() / (1024 * 1024);
		double heapUsagePercent = heapMax > 0 ? (heapUsed * 100.0 / heapMax) : 0.0;
		long nonHeapUsed = ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage().getUsed() / (1024 * 1024);
		int threadCount = ManagementFactory.getThreadMXBean().getThreadCount();
		double cpuUsage = ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage();

		JvmMetricsDto jvm = new JvmMetricsDto(
			heapUsed, heapMax, heapUsagePercent,
			nonHeapUsed, threadCount, cpuUsage
		);

		DashboardOverviewDto dto = new DashboardOverviewDto(
			"UP",
			metricsStore.getUptimeSeconds(),
			totalRequests,
			totalErrors,
			errorRate,
			metricsStore.getAverageLatencyMs(),
			(int) metricsStore.getActiveUserCount(15),
			(int) metricsStore.getActiveUserCount(60),
			jvm
		);

		return ResponseEntity.ok(ResultResponse.of(GET_DASHBOARD_OVERVIEW_SUCCESS, dto));
	}

	@Operation(summary = "Get recent HTTP requests")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "AD002 - Retrieved recent requests.")
	})
	@GetMapping("/requests/recent")
	public ResponseEntity<ResultResponse> getRecentRequests() {
		List<RecentRequestDto> requests = metricsStore.getRecentRequests(100).stream()
			.map(r -> new RecentRequestDto(
				r.timestamp(), r.method(), r.uri(),
				r.status(), r.durationMs(), r.memberId(), r.clientIp()
			))
			.toList();

		return ResponseEntity.ok(ResultResponse.of(GET_DASHBOARD_REQUESTS_SUCCESS, requests));
	}

	@Operation(summary = "Get request timeseries bucketed by minute")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "AD003 - Retrieved request timeseries.")
	})
	@GetMapping("/requests/timeseries")
	public ResponseEntity<ResultResponse> getTimeseries() {
		List<RequestRecord> records = metricsStore.getRecentRequests(100_000);

		Map<Long, List<RequestRecord>> buckets = records.stream()
			.collect(Collectors.groupingBy(
				r -> (r.timestamp() / 60_000) * 60_000,
				TreeMap::new,
				Collectors.toList()
			));

		List<TimeseriesBucketDto> timeseries = buckets.entrySet().stream()
			.map(entry -> {
				long minuteTs = entry.getKey();
				List<RequestRecord> bucket = entry.getValue();
				long count = bucket.size();
				double avgLatency = bucket.stream()
					.mapToLong(RequestRecord::durationMs)
					.average()
					.orElse(0.0);
				long errorCount = bucket.stream()
					.filter(r -> r.status() >= 400)
					.count();
				return new TimeseriesBucketDto(minuteTs, count, avgLatency, errorCount);
			})
			.toList();

		return ResponseEntity.ok(ResultResponse.of(GET_DASHBOARD_TIMESERIES_SUCCESS, timeseries));
	}

	@Operation(summary = "Get per-endpoint statistics")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "AD004 - Retrieved endpoint statistics.")
	})
	@GetMapping("/endpoints")
	public ResponseEntity<ResultResponse> getEndpointStats() {
		List<EndpointStatsDto> endpoints = metricsStore.getEndpointStatsSnapshot().entrySet().stream()
			.map(e -> new EndpointStatsDto(
				e.getKey(),
				e.getValue().callCount(),
				e.getValue().avgLatencyMs(),
				e.getValue().p95LatencyMs(),
				e.getValue().maxLatencyMs()
			))
			.sorted(Comparator.comparingLong(EndpointStatsDto::callCount).reversed())
			.limit(20)
			.toList();

		return ResponseEntity.ok(ResultResponse.of(GET_DASHBOARD_ENDPOINTS_SUCCESS, endpoints));
	}

	@Operation(summary = "Get currently active users")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "AD005 - Retrieved active users.")
	})
	@GetMapping("/users/active")
	public ResponseEntity<ResultResponse> getActiveUsers() {
		Map<Long, Long> activeUsers = metricsStore.getActiveUsers(15);

		List<ActiveUserDto> users = activeUsers.entrySet().stream()
			.map(entry -> {
				Long memberId = entry.getKey();
				String username = memberRepository.findById(memberId)
					.map(member -> member.getUsername())
					.orElse("unknown");
				return new ActiveUserDto(memberId, username, entry.getValue());
			})
			.toList();

		return ResponseEntity.ok(ResultResponse.of(GET_DASHBOARD_ACTIVE_USERS_SUCCESS, users));
	}

	@Operation(summary = "Get HTTP status code breakdown")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "AD006 - Retrieved status code breakdown.")
	})
	@GetMapping("/status-codes")
	public ResponseEntity<ResultResponse> getStatusCodes() {
		Map<Integer, Long> statusCodes = metricsStore.getStatusCodeCounts();

		return ResponseEntity.ok(ResultResponse.of(GET_DASHBOARD_STATUS_CODES_SUCCESS, statusCodes));
	}

	@Operation(summary = "Get infrastructure health (database, Redis)")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "AD007 - Retrieved infrastructure health.")
	})
	@GetMapping("/health")
	public ResponseEntity<ResultResponse> getHealth() {
		// Database health check
		boolean dbUp;
		long dbResponseMs;
		long dbStart = System.currentTimeMillis();
		try (Connection conn = dataSource.getConnection()) {
			dbUp = true;
		} catch (Exception e) {
			log.warn("Database health check failed: {}", e.getMessage());
			dbUp = false;
		}
		dbResponseMs = System.currentTimeMillis() - dbStart;

		// Redis health check
		boolean redisUp = false;
		long redisResponseMs = -1;
		if (redisTemplate != null && redisTemplate.getConnectionFactory() != null) {
			long redisStart = System.currentTimeMillis();
			try {
				redisTemplate.getConnectionFactory().getConnection().close();
				redisUp = true;
			} catch (Exception e) {
				log.warn("Redis health check failed: {}", e.getMessage());
			}
			redisResponseMs = System.currentTimeMillis() - redisStart;
		}

		InfraHealthDto dto = new InfraHealthDto(dbUp, dbResponseMs, redisUp, redisResponseMs);

		return ResponseEntity.ok(ResultResponse.of(GET_DASHBOARD_HEALTH_SUCCESS, dto));
	}
}
