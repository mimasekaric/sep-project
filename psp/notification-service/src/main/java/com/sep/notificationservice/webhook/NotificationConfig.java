package com.sep.notificationservice.webhook;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ objects for status events (payment-contracts.md, section 4.1). transaction-service declares the
 * same ones (OutboxConfig there), whichever service starts first creates them.
 */
@Configuration
public class NotificationConfig {

    public static final String EXCHANGE = "payment.status";
    public static final String QUEUE = "payment.status.webhook";

    @Bean
    TopicExchange paymentStatusExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    Queue webhookQueue() {
        return new Queue(QUEUE);
    }

    @Bean
    Binding webhookBinding(Queue webhookQueue, TopicExchange paymentStatusExchange) {
        return BindingBuilder.bind(webhookQueue).to(paymentStatusExchange).with("status.#");
    }
}
