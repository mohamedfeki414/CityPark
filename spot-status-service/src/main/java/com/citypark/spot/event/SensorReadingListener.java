package com.citypark.spot.event;

import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.citypark.spot.event.EventContracts.EventEnvelope;
import com.citypark.spot.event.EventContracts.SensorReadingPayload;
import com.citypark.spot.service.SpotService;

@Component
public class SensorReadingListener {

    private static final Logger log =
        LoggerFactory.getLogger(SensorReadingListener.class);

    private final ObjectMapper objectMapper;

    private final SpotService spotService;

    public SensorReadingListener(
            ObjectMapper objectMapper,
            SpotService spotService) {

        this.objectMapper = objectMapper;
        this.spotService = spotService;
    }

    @RabbitListener(
        queues = "spot.readings.q",
        concurrency = "1"
    )
    public void receive(Message message)
            throws JsonProcessingException {

        String json = new String(
            message.getBody(),
            StandardCharsets.UTF_8
        );

        log.info("Receiving sensor reading");

        JsonNode root = objectMapper.readTree(json);

        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("JSON invalide");
        }

        JsonNode data = root.path("payload");

        if (!data.isObject()
                || !data.path("occupied").isBoolean()
                || !data.path("sensorEpoch").isIntegralNumber()
                || !data.path("sensorEpoch").canConvertToLong()
                || !data.path("sequence").isIntegralNumber()
                || !data.path("sequence").canConvertToLong()) {

            throw new IllegalArgumentException(
                "Payload invalide"
            );
        }

        EventEnvelope<SensorReadingPayload> event =
            objectMapper.readValue(
                json,
                new TypeReference<
                    EventEnvelope<SensorReadingPayload>>() {}
            );

        if (event.eventId() == null
                || event.occurredAt() == null
                || !"SensorReadingReceived".equals(event.type())
                || event.version() != 1
                || event.payload() == null) {

            throw new IllegalArgumentException(
                "Enveloppe evenement invalide"
            );
        }

        SensorReadingPayload p = event.payload();

        if (invalidId(p.readingId())
                || invalidId(p.sensorId())
                || invalidId(p.spotId())
                || p.measuredAt() == null
                || p.receivedAt() == null
                || p.measuredAt().isAfter(p.receivedAt())
                || p.sensorEpoch() < 0
                || p.sequence() < 0) {

            throw new IllegalArgumentException(
                "Mesure invalide"
            );
        }

        spotService.process(event);
    }

    private boolean invalidId(String value) {

        return value == null
            || value.isBlank()
            || value.length() > 100;
    }
}