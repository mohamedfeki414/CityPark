
package com.citypark.spot.event;

import java.time.Instant;
import java.util.UUID;

public final class EventContracts {

    private EventContracts() {
    }

    public record EventEnvelope<T>(
            UUID eventId,
            String type,
            int version,
            Instant occurredAt,
            T payload
    ) {
    }

    public record SensorReadingPayload(
            String readingId,
            String sensorId,
            String spotId,
            boolean occupied,
            Instant measuredAt,
            Instant receivedAt,
            long sensorEpoch,
            long sequence
    ) {
    }

    public record SpotTransitionPayload(
            String spotId,
            UUID sessionId,
            long stateVersion,
            Instant measuredAt
    ) {
    }
}
