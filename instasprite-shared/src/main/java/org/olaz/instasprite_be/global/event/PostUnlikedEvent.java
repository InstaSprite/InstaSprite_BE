package org.olaz.instasprite_be.global.event;

public record PostUnlikedEvent(
	Long postId,
	Long postOwnerMemberId,
	Long unlikerMemberId
) {}
