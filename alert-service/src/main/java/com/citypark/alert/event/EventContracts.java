
package com.citypark.alert.event;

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

    public record SpotTransitionPayload(
            String spotId,
            UUID sessionId,
            long stateVersion,
            Instant measuredAt
    ) {
    }

    public record OverstayPayload(
            UUID alertId,
            String spotId,
            UUID sessionId,
            long thresholdSeconds,
            long durationSeconds,
            Instant occupiedSince
    ) {
    }
}
