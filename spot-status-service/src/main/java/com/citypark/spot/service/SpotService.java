package com.citypark.spot.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.citypark.spot.dto.*;
import com.citypark.spot.entity.*;
import com.citypark.spot.entity.ParkingSpot.Status;

import com.citypark.spot.event.EventContracts.EventEnvelope;
import com.citypark.spot.event.EventContracts.SensorReadingPayload;
import com.citypark.spot.event.EventContracts.SpotTransitionPayload;

import com.citypark.spot.repository.*;

@Service
public class SpotService {

    private static final Logger log =
            LoggerFactory.getLogger(SpotService.class);

    private final ParkingSpotRepository spotRepository;

    private final ProcessedEventRepository processedRepository;

    private final OutboxEventRepository outboxRepository;

    private final ObjectMapper objectMapper;

    @PersistenceContext
    private EntityManager entityManager;

    public SpotService(
            ParkingSpotRepository spotRepository,
            ProcessedEventRepository processedRepository,
            OutboxEventRepository outboxRepository,
            ObjectMapper objectMapper) {

        this.spotRepository = spotRepository;
        this.processedRepository = processedRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void process(
            EventEnvelope<SensorReadingPayload> event) {

        String eventId = event.eventId().toString();

        // 1. Idempotence
        if (processedRepository.existsById(eventId)) {

            log.info("Duplicate event ignored: {}", eventId);
            return;
        }

        SensorReadingPayload payload = event.payload();

        // 2. Recuperation ou creation de la place
        ParkingSpot spot = spotRepository
                .findForUpdate(payload.spotId())
                .orElseGet(() ->
                    new ParkingSpot(payload.spotId()));

        // 3. Verifier l'association capteur-place
        if (spot.getSensorId() != null
                && !spot.getSensorId().equals(payload.sensorId())) {

            throw new IllegalArgumentException(
                "Capteur incompatible avec cette place"
            );
        }

        // 4. Ignorer les anciennes mesures
        if (!spot.isNewer(
                payload.sensorEpoch(),
                payload.sequence(),
                payload.measuredAt())) {

            entityManager.persist(
                new ProcessedEvent(eventId)
            );

            log.info("Old reading ignored: {}", eventId);
            return;
        }

        Status oldStatus = spot.getStatus();

        String oldSessionId = spot.getSessionId();

        // 5. Mettre a jour la place
        spot.updateReading(
            payload.sensorId(),
            payload.occupied(),
            payload.sensorEpoch(),
            payload.sequence(),
            payload.measuredAt(),
            payload.receivedAt()
        );

        spotRepository.save(spot);

        // 6. Publication en cas de changement d'etat

        if (oldStatus != Status.OCCUPIED
                && spot.getStatus() == Status.OCCUPIED) {

            saveTransition(
                spot,
                spot.getSessionId(),
                "SpotOccupied",
                "spot.occupied",
                payload.measuredAt()
            );

        } else if (oldStatus == Status.OCCUPIED
                && spot.getStatus() == Status.FREE) {

            saveTransition(
                spot,
                oldSessionId,
                "SpotFreed",
                "spot.freed",
                payload.measuredAt()
            );
        }

        // 7. Memoriser l'evenement traite
        entityManager.persist(
            new ProcessedEvent(eventId)
        );

        log.info(
            "Spot {} updated: {}",
            spot.getSpotId(),
            spot.getStatus()
        );
    }

    private void saveTransition(
            ParkingSpot spot,
            String sessionId,
            String type,
            String routingKey,
            Instant measuredAt) {

        UUID eventId = UUID.randomUUID();

        Instant now = Instant.now();

        SpotTransitionPayload payload =
                new SpotTransitionPayload(
                    spot.getSpotId(),
                    UUID.fromString(sessionId),
                    spot.getStateVersion(),
                    measuredAt
                );

        EventEnvelope<SpotTransitionPayload> event =
                new EventEnvelope<>(
                    eventId,
                    type,
                    1,
                    now,
                    payload
                );

        try {

            String json =
                    objectMapper.writeValueAsString(event);

            outboxRepository.save(
                new OutboxEvent(
                    eventId.toString(),
                    routingKey,
                    json,
                    now
                )
            );

        } catch (JsonProcessingException e) {

            throw new IllegalStateException(
                "Erreur de serialisation", e
            );
        }
    }

    @Transactional(readOnly = true)
    public List<SpotDto> findAll() {

        return spotRepository.findAll()
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public SpotDto findById(String spotId) {

        ParkingSpot spot = spotRepository
                .findById(spotId)
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Place inconnue"
                    )
                );

        return toDto(spot);
    }

    @Transactional
    public SpotDto register(SpotRequest request) {

        ParkingSpot spot = spotRepository
                .findForUpdate(request.spotId())
                .orElseGet(() ->
                    new ParkingSpot(request.spotId()));

        spot.setCoordinates(
            request.latitude(),
            request.longitude()
        );

        return toDto(spotRepository.save(spot));
    }

    private SpotDto toDto(ParkingSpot spot) {

        boolean fresh = spot.getLastMeasuredAt() != null
            && Duration.between(
                spot.getLastMeasuredAt(),
                Instant.now()
            ).compareTo(Duration.ofSeconds(90)) <= 0;

        return new SpotDto(
            spot.getSpotId(),
            spot.getSensorId(),
            spot.getStatus().name(),
            spot.getLatitude(),
            spot.getLongitude(),
            spot.getLastMeasuredAt(),
            spot.getLastUpdatedAt(),
            spot.getStateVersion(),
            spot.getSessionId(),
            fresh
        );
    }
}