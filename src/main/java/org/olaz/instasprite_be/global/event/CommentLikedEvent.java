package org.olaz.instasprite_be.global.event;

public record CommentLikedEvent(
	Long commentId,
	Long postId,
	Long commentOwnerMemberId,
	Long likerMemberId
) {}
