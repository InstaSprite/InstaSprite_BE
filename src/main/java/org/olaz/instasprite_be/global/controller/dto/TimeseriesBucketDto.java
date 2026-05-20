package org.olaz.instasprite_be.global.controller.dto;

public record TimeseriesBucketDto(
	long timestampMinute,
	long requestCount,
	double avgLatencyMs,
	long errorCount
) {}
