package com.citypark.alert.event;

import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.citypark.alert.event.EventContracts.EventEnvelope;
import com.citypark.alert.event.EventContracts.SpotTransitionPayload;

import com.citypark.alert.service.AlertService;

@Component
public class SpotTransitionListener {

    private static final Logger log =
        LoggerFactory.getLogger(SpotTransitionListener.class);

    private final ObjectMapper objectMapper;
    private final AlertService alertService;

    public SpotTransitionListener(
            ObjectMapper objectMapper,
            AlertService alertService) {

        this.objectMapper = objectMapper;
        this.alertService = alertService;
    }

    @RabbitListener(
        queues = "alert.spot.q",
        concurrency = "1"
    )
    public void receive(Message message)
            throws JsonProcessingException {

        String json = new String(
            message.getBody(),
            StandardCharsets.UTF_8
        );

        log.info("Receiving spot transition");

        EventEnvelope<SpotTransitionPayload> event =
            objectMapper.readValue(
                json,
                new TypeReference<
                    EventEnvelope<SpotTransitionPayload>>() {}
            );

        if (event == null
                || event.eventId() == null
                || event.occurredAt() == null
                || event.version() != 1
                || event.payload() == null
                || (!"SpotOccupied".equals(event.type())
                    && !"SpotFreed".equals(event.type()))) {

            throw new IllegalArgumentException(
                "Evenement invalide"
            );
        }

        SpotTransitionPayload p = event.payload();

        if (p.spotId() == null
                || p.spotId().isBlank()
                || p.spotId().length() > 100
                || p.sessionId() == null
                || p.measuredAt() == null
                || p.stateVersion() <= 0) {

            throw new IllegalArgumentException(
                "Transition invalide"
            );
        }

        alertService.process(event);
    }
}