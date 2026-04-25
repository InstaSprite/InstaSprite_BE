package org.olaz.instasprite_be.global.event;

public record PostLikedEvent(
	Long postId,
	Long postOwnerMemberId,
	Long likerMemberId
) {}
