package org.olaz.instasprite_be.global.event;

public record CommentUnlikedEvent(
	Long commentId,
	Long postId,
	Long commentOwnerMemberId,
	Long unlikerMemberId
) {}
