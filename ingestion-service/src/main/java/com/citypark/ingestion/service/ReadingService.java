package com.citypark.ingestion.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.citypark.ingestion.dto.ReadingRequest;
import com.citypark.ingestion.dto.ReadingReceipt;

import com.citypark.ingestion.entity.Sensor;
import com.citypark.ingestion.entity.SensorReading;
import com.citypark.ingestion.entity.OutboxEvent;

import com.citypark.ingestion.event.EventContracts.EventEnvelope;
import com.citypark.ingestion.event.EventContracts.SensorReadingPayload;

import com.citypark.ingestion.repository.SensorRepository;
import com.citypark.ingestion.repository.SensorReadingRepository;
import com.citypark.ingestion.repository.OutboxEventRepository;

@Service
public class ReadingService {

    private final SensorRepository sensorRepository;
    private final SensorReadingRepository readingRepository;
    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public ReadingService(
            SensorRepository sensorRepository,
            SensorReadingRepository readingRepository,
            OutboxEventRepository outboxRepository,
            ObjectMapper objectMapper) {

        this.sensorRepository = sensorRepository;
        this.readingRepository = readingRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ReadingReceipt receive(ReadingRequest request) {

        // 1. Verifier que le capteur existe
        Sensor sensor = sensorRepository
                .findForUpdate(request.sensorId())
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Capteur inconnu"
                ));

        Instant measuredAt = request.measuredAt()
                .truncatedTo(ChronoUnit.MICROS);

        // 2. Verifier si la mesure existe deja
        Optional<SensorReading> existing =
                readingRepository.findBySensorIdAndReadingId(
                    sensor.getSensorId(),
                    request.readingId()
                );

        if (existing.isPresent()) {

            SensorReading old = existing.get();

            if (old.isOccupied() != request.occupied()
                    || old.getSensorEpoch() != request.sensorEpoch()
                    || old.getSequence() != request.sequence()
                    || !old.getMeasuredAt().equals(measuredAt)) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "readingId deja utilise avec des donnees differentes"
                );
            }

            return new ReadingReceipt(
                old.getEventId(),
                old.getReadingId(),
                "DUPLICATE"
            );
        }

        // 3. Generer un identifiant unique pour l'evenement
        UUID eventId = UUID.randomUUID();

        Instant receivedAt = Instant.now()
                .truncatedTo(ChronoUnit.MICROS);

        // 4. Enregistrer la mesure
        SensorReading reading = new SensorReading(
            request.readingId(),
            sensor.getSensorId(),
            sensor.getSpotId(),
            request.occupied(),
            measuredAt,
            receivedAt,
            request.sensorEpoch(),
            request.sequence(),
            eventId.toString()
        );

        readingRepository.save(reading);

        // 5. Construire le payload de l'evenement
        SensorReadingPayload payload = new SensorReadingPayload(
            request.readingId(),
            sensor.getSensorId(),
            sensor.getSpotId(),
            request.occupied(),
            measuredAt,
            receivedAt,
            request.sensorEpoch(),
            request.sequence()
        );

        EventEnvelope<SensorReadingPayload> event =
                new EventEnvelope<>(
                    eventId,
                    "SensorReadingReceived",
                    1,
                    receivedAt,
                    payload
                );

        // 6. Enregistrer l'evenement dans l'Outbox
        try {

            String json = objectMapper.writeValueAsString(event);

            OutboxEvent outboxEvent = new OutboxEvent(
                eventId.toString(),
                "sensor.reading.received",
                json,
                receivedAt
            );

            outboxRepository.save(outboxEvent);

        } catch (JsonProcessingException e) {
            throw new IllegalStateException(
                "Impossible de serialiser l'evenement", e
            );
        }

        // 7. Retourner l'accuse de reception
        return new ReadingReceipt(
            eventId.toString(),
            request.readingId(),
            "ACCEPTED"
        );
    }
}