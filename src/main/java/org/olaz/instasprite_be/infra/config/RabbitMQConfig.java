package org.olaz.instasprite_be.infra.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

	public static final String EXCHANGE = "instasprite.exchange";

	public static final String QUEUE_POST_CREATED = "instasprite.post.created";
	public static final String QUEUE_POST_DELETED = "instasprite.post.deleted";
	public static final String QUEUE_POST_LIKED = "instasprite.post.liked";
	public static final String QUEUE_POST_UNLIKED = "instasprite.post.unliked";
	public static final String QUEUE_COMMENT_CREATED = "instasprite.comment.created";
	public static final String QUEUE_COMMENT_LIKED = "instasprite.comment.liked";
	public static final String QUEUE_COMMENT_UNLIKED = "instasprite.comment.unliked";
	public static final String QUEUE_USER_FOLLOWED = "instasprite.user.followed";

	public static final String KEY_POST_CREATED = "post.created";
	public static final String KEY_POST_DELETED = "post.deleted";
	public static final String KEY_POST_LIKED = "post.liked";
	public static final String KEY_POST_UNLIKED = "post.unliked";
	public static final String KEY_COMMENT_CREATED = "comment.created";
	public static final String KEY_COMMENT_LIKED = "comment.liked";
	public static final String KEY_COMMENT_UNLIKED = "comment.unliked";
	public static final String KEY_USER_FOLLOWED = "user.followed";

	@Bean
	public TopicExchange instaspriteExchange() {
		return new TopicExchange(EXCHANGE);
	}

	@Bean
	public Queue postCreatedQueue() {
		return new Queue(QUEUE_POST_CREATED, true);
	}

	@Bean
	public Queue postDeletedQueue() {
		return new Queue(QUEUE_POST_DELETED, true);
	}

	@Bean
	public Queue postLikedQueue() {
		return new Queue(QUEUE_POST_LIKED, true);
	}

	@Bean
	public Queue postUnlikedQueue() {
		return new Queue(QUEUE_POST_UNLIKED, true);
	}

	@Bean
	public Queue commentCreatedQueue() {
		return new Queue(QUEUE_COMMENT_CREATED, true);
	}

	@Bean
	public Queue commentLikedQueue() {
		return new Queue(QUEUE_COMMENT_LIKED, true);
	}

	@Bean
	public Queue commentUnlikedQueue() {
		return new Queue(QUEUE_COMMENT_UNLIKED, true);
	}

	@Bean
	public Queue userFollowedQueue() {
		return new Queue(QUEUE_USER_FOLLOWED, true);
	}

	@Bean
	public Binding postCreatedBinding(Queue postCreatedQueue, TopicExchange instaspriteExchange) {
		return BindingBuilder.bind(postCreatedQueue).to(instaspriteExchange).with(KEY_POST_CREATED);
	}

	@Bean
	public Binding postDeletedBinding(Queue postDeletedQueue, TopicExchange instaspriteExchange) {
		return BindingBuilder.bind(postDeletedQueue).to(instaspriteExchange).with(KEY_POST_DELETED);
	}

	@Bean
	public Binding postLikedBinding(Queue postLikedQueue, TopicExchange instaspriteExchange) {
		return BindingBuilder.bind(postLikedQueue).to(instaspriteExchange).with(KEY_POST_LIKED);
	}

	@Bean
	public Binding postUnlikedBinding(Queue postUnlikedQueue, TopicExchange instaspriteExchange) {
		return BindingBuilder.bind(postUnlikedQueue).to(instaspriteExchange).with(KEY_POST_UNLIKED);
	}

	@Bean
	public Binding commentCreatedBinding(Queue commentCreatedQueue, TopicExchange instaspriteExchange) {
		return BindingBuilder.bind(commentCreatedQueue).to(instaspriteExchange).with(KEY_COMMENT_CREATED);
	}

	@Bean
	public Binding commentLikedBinding(Queue commentLikedQueue, TopicExchange instaspriteExchange) {
		return BindingBuilder.bind(commentLikedQueue).to(instaspriteExchange).with(KEY_COMMENT_LIKED);
	}

	@Bean
	public Binding commentUnlikedBinding(Queue commentUnlikedQueue, TopicExchange instaspriteExchange) {
		return BindingBuilder.bind(commentUnlikedQueue).to(instaspriteExchange).with(KEY_COMMENT_UNLIKED);
	}

	@Bean
	public Binding userFollowedBinding(Queue userFollowedQueue, TopicExchange instaspriteExchange) {
		return BindingBuilder.bind(userFollowedQueue).to(instaspriteExchange).with(KEY_USER_FOLLOWED);
	}

	@Bean
	public MessageConverter jacksonMessageConverter() {
		return new Jackson2JsonMessageConverter();
	}
}
