package org.olaz.instasprite_be.global.controller.dto;

public record InfraHealthDto(
	boolean databaseUp,
	long dbResponseMs,
	boolean redisUp,
	long redisResponseMs
) {}
