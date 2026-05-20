package org.olaz.instasprite_be.global.controller.dto;

public record DashboardOverviewDto(
	String serverStatus,
	long uptimeSeconds,
	long totalRequests,
	long totalErrors,
	double errorRatePercent,
	double avgLatencyMs,
	int activeUsers15m,
	int activeUsers1h,
	JvmMetricsDto jvm
) {}
