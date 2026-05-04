package org.olaz.instasprite_be.infra.messaging;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.global.event.CommentCreatedEvent;
import org.olaz.instasprite_be.global.event.CommentLikedEvent;
import org.olaz.instasprite_be.global.event.CommentMentionedEvent;
import org.olaz.instasprite_be.global.event.CommentUnlikedEvent;
import org.olaz.instasprite_be.global.event.PostCreatedEvent;
import org.olaz.instasprite_be.global.event.PostDeletedEvent;
import org.olaz.instasprite_be.global.event.PostLikedEvent;
import org.olaz.instasprite_be.global.event.PostMentionedEvent;
import org.olaz.instasprite_be.global.event.PostUnlikedEvent;
import org.olaz.instasprite_be.global.event.UserFollowedEvent;

@Slf4j
@Component
@RequiredArgsConstructor
public class EventPublisher {

	private final ApplicationEventPublisher applicationEventPublisher;

	public void publish(PostCreatedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	public void publish(PostDeletedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	public void publish(PostLikedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	public void publish(PostUnlikedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	public void publish(CommentCreatedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	public void publish(CommentLikedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	public void publish(CommentUnlikedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	public void publish(UserFollowedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	public void publish(PostMentionedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	public void publish(CommentMentionedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	public void publish(org.olaz.instasprite_be.global.event.PostEditedEvent event) {
		applicationEventPublisher.publishEvent(event);
	}
}
