package org.olaz.instasprite_be.global.controller.dto;

public record EndpointStatsDto(
	String endpoint,
	long callCount,
	double avgLatencyMs,
	long p95LatencyMs,
	long maxLatencyMs
) {}
