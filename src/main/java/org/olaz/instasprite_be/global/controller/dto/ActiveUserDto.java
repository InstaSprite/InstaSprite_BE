package org.olaz.instasprite_be.global.controller.dto;

public record ActiveUserDto(
	Long memberId,
	String username,
	long lastSeenTimestamp
) {}
