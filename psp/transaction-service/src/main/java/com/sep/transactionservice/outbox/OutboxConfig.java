package com.sep.transactionservice.outbox;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * RabbitMQ objects for status events (payment-contracts.md, section 4.1). notification-service declares the same
 * ones; declaring them here too means no event is lost if transaction-service publishes before
 * notification-service has ever started (a message to an exchange without a queue would be dropped).
 */
@Configuration
@EnableScheduling // OutboxPublisher
public class OutboxConfig {

    public static final String EXCHANGE = "payment.status";
    public static final String QUEUE = "payment.status.webhook";

    @Bean
    TopicExchange paymentStatusExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    Queue webhookQueue() {
        return new Queue(QUEUE); // durable: survives a RabbitMQ restart
    }

    /** Routing key status.<merchantId>; this queue takes the events of every merchant. */
    @Bean
    Binding webhookBinding(Queue webhookQueue, TopicExchange paymentStatusExchange) {
        return BindingBuilder.bind(webhookQueue).to(paymentStatusExchange).with("status.#");
    }
}
