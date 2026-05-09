package org.olaz.instasprite_be.hashtag.service;

import org.olaz.instasprite_be.global.event.PostCreatedEvent;
import org.olaz.instasprite_be.global.event.PostDeletedEvent;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class HashtagEventListener {

	private final HashtagService hashtagService;

	@ApplicationModuleListener
	void onPostCreated(PostCreatedEvent event) {
		log.info("Hashtag processing for new post: postId={}", event.postId());
		hashtagService.registerHashtags(event.postId(), event.hashtags());
	}

	@ApplicationModuleListener
	void onPostEdited(org.olaz.instasprite_be.global.event.PostEditedEvent event) {
		log.info("Hashtag updating for edited post: postId={}", event.postId());
		hashtagService.updateHashtags(event.postId(), event.oldHashtags(), event.newHashtags());
	}

	@ApplicationModuleListener
	void onPostDeleted(PostDeletedEvent event) {
		log.info("Hashtag cleanup for deleted post: postId={}", event.postId());
		// Hashtags are unregistered synchronously in PostService to prevent TransientObjectException
	}
}
