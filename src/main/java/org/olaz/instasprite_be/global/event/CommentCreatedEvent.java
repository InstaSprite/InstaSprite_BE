package org.olaz.instasprite_be.global.event;

public record CommentCreatedEvent(
	Long commentId,
	Long postId,
	Long postOwnerMemberId,
	Long commenterMemberId,
	Long parentCommentOwnerId,
	String content
) {}
