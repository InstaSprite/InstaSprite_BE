package org.olaz.instasprite_be.global.controller.dto;

public record RecentRequestDto(
	long timestamp,
	String method,
	String uri,
	int status,
	long durationMs,
	Long memberId,
	String clientIp
) {}
