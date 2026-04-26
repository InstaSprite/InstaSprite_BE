package org.olaz.instasprite_be.feed.service;

import org.olaz.instasprite_be.global.event.PostCreatedEvent;
import org.olaz.instasprite_be.global.event.PostDeletedEvent;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class TimelineEventListener {

	private final TimelineService timelineService;

	@ApplicationModuleListener
	public void onPostCreated(PostCreatedEvent event) {
		log.info("TimelineEventListener received PostCreatedEvent for postId {}", event.postId());
		timelineService.pushPostToFollowers(event.postId(), event.authorMemberId());
	}

	@ApplicationModuleListener
	public void onPostDeleted(PostDeletedEvent event) {
		log.info("TimelineEventListener received PostDeletedEvent for postId {}", event.postId());
		timelineService.removePostFromFollowers(event.postId(), event.authorMemberId());
	}
}
