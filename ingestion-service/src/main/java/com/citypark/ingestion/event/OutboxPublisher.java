package com.citypark.ingestion.event;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.MessageDeliveryMode;

import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.citypark.ingestion.entity.OutboxEvent;
import com.citypark.ingestion.repository.OutboxEventRepository;

@Component
public class OutboxPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(OutboxPublisher.class);

    private static final String EXCHANGE = "citypark.events";

    private final OutboxEventRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;

    public OutboxPublisher(
            OutboxEventRepository outboxRepository,
            RabbitTemplate rabbitTemplate) {

        this.outboxRepository = outboxRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelay = 500)
    public void publishPendingEvents() {

        var events = outboxRepository
            .findTop100ByPublishedAtIsNullOrderByCreatedAtAscIdAsc();

        for (OutboxEvent event : events) {

            try {

                MessageProperties properties = new MessageProperties();

                properties.setContentType(
                    MessageProperties.CONTENT_TYPE_JSON
                );

                properties.setContentEncoding("UTF-8");

                properties.setDeliveryMode(
                    MessageDeliveryMode.PERSISTENT
                );

                properties.setMessageId(event.getEventId());

                Message message = new Message(
                    event.getPayload().getBytes(StandardCharsets.UTF_8),
                    properties
                );

                CorrelationData correlationData =
                        new CorrelationData(UUID.randomUUID().toString());

                rabbitTemplate.send(
                    EXCHANGE,
                    event.getRoutingKey(),
                    message,
                    correlationData
                );

                CorrelationData.Confirm confirm =
                        correlationData.getFuture()
                                .get(5, TimeUnit.SECONDS);

                if (!confirm.isAck()
                        || correlationData.getReturned() != null) {

                    log.warn(
                        "Publication non confirmee : {}",
                        event.getEventId()
                    );

                    return;
                }

                event.markPublished();

                outboxRepository.save(event);

                log.info(
                    "Event published: {}",
                    event.getEventId()
                );

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();
                return;

            } catch (Exception e) {

                log.warn(
                    "Publication reportee : {} - {}",
                    event.getEventId(),
                    e.getMessage()
                );

                return;
            }
        }
    }
}