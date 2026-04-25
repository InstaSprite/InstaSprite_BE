package org.olaz.instasprite_be.infra.messaging;

import static org.olaz.instasprite_be.infra.config.RabbitMQConfig.*;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.global.event.CommentCreatedEvent;
import org.olaz.instasprite_be.global.event.CommentLikedEvent;
import org.olaz.instasprite_be.global.event.CommentUnlikedEvent;
import org.olaz.instasprite_be.global.event.PostCreatedEvent;
import org.olaz.instasprite_be.global.event.PostDeletedEvent;
import org.olaz.instasprite_be.global.event.PostLikedEvent;
import org.olaz.instasprite_be.global.event.PostUnlikedEvent;
import org.olaz.instasprite_be.global.event.UserFollowedEvent;

@Slf4j
@Component
@RequiredArgsConstructor
public class EventPublisher {

	private final RabbitTemplate rabbitTemplate;

	public void publish(PostCreatedEvent event) {
		send(KEY_POST_CREATED, event);
	}

	public void publish(PostDeletedEvent event) {
		send(KEY_POST_DELETED, event);
	}

	public void publish(PostLikedEvent event) {
		send(KEY_POST_LIKED, event);
	}

	public void publish(PostUnlikedEvent event) {
		send(KEY_POST_UNLIKED, event);
	}

	public void publish(CommentCreatedEvent event) {
		send(KEY_COMMENT_CREATED, event);
	}

	public void publish(CommentLikedEvent event) {
		send(KEY_COMMENT_LIKED, event);
	}

	public void publish(CommentUnlikedEvent event) {
		send(KEY_COMMENT_UNLIKED, event);
	}

	public void publish(UserFollowedEvent event) {
		send(KEY_USER_FOLLOWED, event);
	}

	private void send(String routingKey, Object event) {
		log.debug("Publishing event [{}]: {}", routingKey, event);
		rabbitTemplate.convertAndSend(EXCHANGE, routingKey, event);
	}
}
