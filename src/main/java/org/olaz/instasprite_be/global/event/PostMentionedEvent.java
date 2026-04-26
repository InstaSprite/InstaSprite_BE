package org.olaz.instasprite_be.global.event;

import java.util.List;

public record PostMentionedEvent(
	Long postId,
	Long authorId,
	List<String> mentionedUsernames
) {}
