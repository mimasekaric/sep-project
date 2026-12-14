package com.sep.transactionservice.outbox;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Second half of the transactional outbox: sends the saved status events to RabbitMQ and marks them as sent.
 * If RabbitMQ is down nothing is lost - the events stay unsent and the next round tries again (spec case 2).
 * An event can be sent twice (e.g. a crash right after sending); the merchant must handle repeats anyway.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outbox;
    private final RabbitTemplate rabbitTemplate;

    public OutboxPublisher(OutboxEventRepository outbox, RabbitTemplate rabbitTemplate) {
        this.outbox = outbox;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${psp.outbox.every:2s}")
    @Transactional
    public void publish() {
        List<OutboxEvent> events = outbox.findTop50BySentFalseOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                rabbitTemplate.send(OutboxConfig.EXCHANGE, "status." + event.getTransaction().getMerchantId(),
                    toMessage(event));
            } catch (AmqpException e) {
                // RabbitMQ is not available: keep the rest for the next round
                log.warn("Could not publish outbox event {}, will retry: {}", event.getId(), e.getMessage());
                return;
            }
            event.setSent(true);
        }
    }

    /**
     * The event id is made from the outbox row id, so a resent event has the same id (X-PSP-Event-Id stays the
     * same on every retry, as the contract says).
     */
    private static Message toMessage(OutboxEvent event) {
        String eventId = UUID.nameUUIDFromBytes(("outbox-" + event.getId()).getBytes(StandardCharsets.UTF_8))
            .toString();
        return MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
            .setContentType(MessageProperties.CONTENT_TYPE_JSON)
            .setMessageId(eventId)
            .build();
    }
}
