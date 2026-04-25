package org.olaz.instasprite_be.global.event;

public record PostCreatedEvent(
	Long postId,
	Long authorMemberId,
	String content
) {}
