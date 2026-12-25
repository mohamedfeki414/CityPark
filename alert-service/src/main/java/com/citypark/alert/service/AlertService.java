package com.citypark.alert.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.citypark.alert.dto.*;
import com.citypark.alert.entity.*;
import com.citypark.alert.repository.*;

import com.citypark.alert.event.EventContracts.EventEnvelope;
import com.citypark.alert.event.EventContracts.SpotTransitionPayload;
import com.citypark.alert.event.EventContracts.OverstayPayload;

@Service
public class AlertService {

    private static final Logger log =
        LoggerFactory.getLogger(AlertService.class);

    private final ParkingSessionRepository sessionRepository;
    private final ParkingAlertRepository alertRepository;
    private final ProcessedEventRepository processedRepository;
    private final OutboxEventRepository outboxRepository;
    private final AlertConfigRepository configRepository;
    private final ObjectMapper objectMapper;

    private final long defaultThreshold;

    @PersistenceContext
    private EntityManager entityManager;

    public AlertService(
            ParkingSessionRepository sessionRepository,
            ParkingAlertRepository alertRepository,
            ProcessedEventRepository processedRepository,
            OutboxEventRepository outboxRepository,
            AlertConfigRepository configRepository,
            ObjectMapper objectMapper,
            @Value("${citypark.parking.max-duration-seconds:7200}")
            long defaultThreshold) {

        this.sessionRepository = sessionRepository;
        this.alertRepository = alertRepository;
        this.processedRepository = processedRepository;
        this.outboxRepository = outboxRepository;
        this.configRepository = configRepository;
        this.objectMapper = objectMapper;
        this.defaultThreshold = defaultThreshold;
    }

    @Transactional
    public void process(
            EventEnvelope<SpotTransitionPayload> event) {

        String eventId = event.eventId().toString();

        if (processedRepository.existsById(eventId)) {
            log.info("Duplicate event ignored: {}", eventId);
            return;
        }

        SpotTransitionPayload p = event.payload();

        String sessionId = p.sessionId().toString();

        ParkingSession latest = sessionRepository
            .findTopBySpotIdOrderByStateVersionDesc(p.spotId())
            .orElse(null);

        // Ignorer les anciennes versions
        if (latest != null
                && p.stateVersion() <= latest.getStateVersion()) {

            entityManager.persist(
                new ProcessedEvent(eventId)
            );

            log.info("Old spot event ignored: {}", eventId);
            return;
        }

        ParkingSession session = sessionRepository
            .findById(sessionId)
            .orElse(null);

        if (session != null
                && !session.getSpotId().equals(p.spotId())) {

            throw new IllegalArgumentException(
                "Session incompatible avec la place"
            );
        }

        // Fermer une ancienne session si necessaire
        if (latest != null
                && latest.isOpen()
                && !latest.getSessionId().equals(sessionId)) {

            latest.close(
                p.measuredAt(),
                latest.getStateVersion()
            );

            closeAlert(latest.getSessionId());
        }

        if ("SpotOccupied".equals(event.type())) {

            if (session != null) {
                throw new IllegalArgumentException(
                    "Identifiant de session deja utilise"
                );
            }

            session = new ParkingSession(
                sessionId,
                p.spotId(),
                p.measuredAt(),
                p.stateVersion()
            );

            sessionRepository.save(session);

            log.info("Session opened: {}", sessionId);

        } else if ("SpotFreed".equals(event.type())) {

            if (session == null) {

                session = new ParkingSession(
                    sessionId,
                    p.spotId(),
                    null,
                    p.stateVersion()
                );
            }

            session.close(
                p.measuredAt(),
                p.stateVersion()
            );

            sessionRepository.save(session);

            closeAlert(sessionId);

            log.info("Session closed: {}", sessionId);
        }

        entityManager.persist(
            new ProcessedEvent(eventId)
        );
    }

    private void closeAlert(String sessionId) {

        alertRepository.findBySessionIdAndType(
            sessionId, "OVERSTAY"
        ).ifPresent(alert -> {

            if (alert.getStatus()
                    != ParkingAlert.Status.CLOSED) {

                alert.close(Instant.now());
                alertRepository.save(alert);
            }
        });
    }

    @Transactional
    public void checkOverstays() {

        long threshold = currentThreshold();

        Instant now = Instant.now();

        List<ParkingSession> sessions =
            sessionRepository.findOpenSessions();

        for (ParkingSession session : sessions) {

            long duration = Duration.between(
                session.getOccupiedSince(),
                now
            ).getSeconds();

            if (duration < threshold) {
                continue;
            }

            // Une seule alerte par session
            if (alertRepository.findBySessionIdAndType(
                    session.getSessionId(),
                    "OVERSTAY").isPresent()) {

                continue;
            }

            UUID alertId = UUID.randomUUID();

            ParkingAlert alert = new ParkingAlert(
                alertId.toString(),
                session.getSessionId(),
                session.getSpotId(),
                threshold,
                duration,
                now
            );

            entityManager.persist(alert);

            OverstayPayload payload = new OverstayPayload(
                alertId,
                session.getSpotId(),
                UUID.fromString(session.getSessionId()),
                threshold,
                duration,
                session.getOccupiedSince()
            );

            UUID eventId = UUID.randomUUID();

            EventEnvelope<OverstayPayload> event =
                new EventEnvelope<>(
                    eventId,
                    "OverstayDetected",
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
                        "alert.overstay.detected",
                        json,
                        now
                    )
                );

            } catch (JsonProcessingException e) {

                throw new IllegalStateException(
                    "Erreur de serialisation", e
                );
            }

            log.info(
                "Overstay detected: spot={}, duration={}s",
                session.getSpotId(),
                duration
            );
        }
    }

    private long currentThreshold() {

        return configRepository.findById(1L)
            .map(AlertConfig::getThresholdSeconds)
            .orElse(defaultThreshold);
    }

    @Transactional(readOnly = true)
    public ThresholdDto getConfig() {
        return new ThresholdDto(currentThreshold());
    }

    @Transactional
    public ThresholdDto updateConfig(ThresholdDto dto) {

        configRepository.save(
            new AlertConfig(dto.thresholdSeconds())
        );

        return dto;
    }

    @Transactional(readOnly = true)
    public List<AlertDto> findAll() {

        return alertRepository.findAll()
            .stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional
    public AlertDto acknowledge(String id, AlertUpdate update) {

        if (!"ACKNOWLEDGED".equals(update.status())) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Statut demande invalide"
            );
        }

        ParkingAlert alert = alertRepository.findById(id)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Alerte inconnue"
                )
            );

        if (alert.getStatus() == ParkingAlert.Status.CLOSED) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Alerte deja fermee"
            );
        }

        alert.acknowledge();

        return toDto(alertRepository.save(alert));
    }

    private AlertDto toDto(ParkingAlert a) {

        return new AlertDto(
            a.getAlertId(),
            a.getSessionId(),
            a.getSpotId(),
            a.getType(),
            a.getStatus().name(),
            a.getThresholdSeconds(),
            a.getDurationSeconds(),
            a.getDetectedAt(),
            a.getClosedAt()
        );
    }
}