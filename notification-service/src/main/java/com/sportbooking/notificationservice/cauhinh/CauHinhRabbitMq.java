/**
 * File: CauHinhRabbitMq.java
 * Muc dich: Khai bao Exchange, Queue, Dead Letter Queue (DLQ), Binding va bo chuyen doi JSON cho RabbitMQ.
 */
package com.sportbooking.notificationservice.cauhinh;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CauHinhRabbitMq {

    public static final String NOTIFICATION_EXCHANGE = "sportbooking.notification.exchange";
    public static final String NOTIFICATION_QUEUE = "sportbooking.notification.queue";
    public static final String NOTIFICATION_ROUTING_PATTERN = "notification.#";

    public static final String NOTIFICATION_DLX = "sportbooking.notification.dlx";
    public static final String NOTIFICATION_DLQ = "sportbooking.notification.dlq";
    public static final String NOTIFICATION_DLQ_ROUTING_KEY = "notification.dead";

    @Bean
    public TopicExchange notificationExchange() {
        return new TopicExchange(NOTIFICATION_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange notificationDeadLetterExchange() {
        return new DirectExchange(NOTIFICATION_DLX, true, false);
    }

    @Bean
    public Queue notificationDeadLetterQueue() {
        return QueueBuilder.durable(NOTIFICATION_DLQ).build();
    }

    @Bean
    public Binding notificationDeadLetterBinding(Queue notificationDeadLetterQueue, DirectExchange notificationDeadLetterExchange) {
        return BindingBuilder.bind(notificationDeadLetterQueue)
                .to(notificationDeadLetterExchange)
                .with(NOTIFICATION_DLQ_ROUTING_KEY);
    }

    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .withArgument("x-dead-letter-exchange", NOTIFICATION_DLX)
                .withArgument("x-dead-letter-routing-key", NOTIFICATION_DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding notificationBinding(Queue notificationQueue, TopicExchange notificationExchange) {
        return BindingBuilder.bind(notificationQueue)
                .to(notificationExchange)
                .with(NOTIFICATION_ROUTING_PATTERN);
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
