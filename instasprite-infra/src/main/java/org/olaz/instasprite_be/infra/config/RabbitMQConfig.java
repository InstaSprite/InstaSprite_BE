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

    // ---- Exchange ----
    public static final String EXCHANGE_NAME = "instasprite.exchange";

    // ---- Queue names ----
    public static final String QUEUE_HASHTAG_PARSE = "instasprite.hashtag.parse";
    public static final String QUEUE_NOTIFICATION_SEND = "instasprite.notification.send";
    public static final String QUEUE_FOLLOW_EVENT = "instasprite.follow.event";

    // ---- Routing keys ----
    public static final String ROUTING_HASHTAG_PARSE = "hashtag.parse";
    public static final String ROUTING_NOTIFICATION_SEND = "notification.send";
    public static final String ROUTING_FOLLOW_EVENT = "follow.event";

    // ---- Exchange ----
    @Bean
    public TopicExchange instaspriteExchange() {
        return new TopicExchange(EXCHANGE_NAME);
    }

    // ---- Queues ----
    @Bean
    public Queue hashtagParseQueue() {
        return new Queue(QUEUE_HASHTAG_PARSE, true);
    }

    @Bean
    public Queue notificationSendQueue() {
        return new Queue(QUEUE_NOTIFICATION_SEND, true);
    }

    @Bean
    public Queue followEventQueue() {
        return new Queue(QUEUE_FOLLOW_EVENT, true);
    }

    // ---- Bindings ----
    @Bean
    public Binding hashtagBinding(Queue hashtagParseQueue, TopicExchange instaspriteExchange) {
        return BindingBuilder.bind(hashtagParseQueue).to(instaspriteExchange).with(ROUTING_HASHTAG_PARSE);
    }

    @Bean
    public Binding notificationBinding(Queue notificationSendQueue, TopicExchange instaspriteExchange) {
        return BindingBuilder.bind(notificationSendQueue).to(instaspriteExchange).with(ROUTING_NOTIFICATION_SEND);
    }

    @Bean
    public Binding followBinding(Queue followEventQueue, TopicExchange instaspriteExchange) {
        return BindingBuilder.bind(followEventQueue).to(instaspriteExchange).with(ROUTING_FOLLOW_EVENT);
    }

    // ---- Message Converter (JSON) ----
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
