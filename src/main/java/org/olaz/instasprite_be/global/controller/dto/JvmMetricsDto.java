package org.olaz.instasprite_be.global.controller.dto;

public record JvmMetricsDto(
	long heapUsedMb,
	long heapMaxMb,
	double heapUsagePercent,
	long nonHeapUsedMb,
	int threadCount,
	double cpuUsage
) {}
