package org.olaz.instasprite_be.global.event;

import java.util.List;

public record CommentMentionedEvent(
	Long postId,
    Long commentId,
	Long authorId,
	List<String> mentionedUsernames
) {}
