package org.olaz.instasprite_be.global.event;

public record PostDeletedEvent(
	Long postId,
	Long authorMemberId,
	String content
) {}
