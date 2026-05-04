package org.olaz.instasprite_be.global.event;

import java.util.List;

public record PostDeletedEvent(
	Long postId,
	Long authorMemberId,
	String content,
	List<String> hashtags
) {}
