package org.olaz.instasprite_be.global.event;

import java.util.List;

public record PostEditedEvent(
	Long postId,
	List<String> oldHashtags,
	List<String> newHashtags
) {}
