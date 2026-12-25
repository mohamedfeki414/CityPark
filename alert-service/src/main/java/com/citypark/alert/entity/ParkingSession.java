package com.citypark.alert.entity;

import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(
    name = "parking_sessions",
    indexes = {
        @Index(
            name = "idx_session_spot_version",
            columnList = "spot_id,state_version"
        )
    }
)
public class ParkingSession {

    @Id
    @Column(length = 36)
    private String sessionId;

    @Column(name = "spot_id", nullable = false, length = 100)
    private String spotId;

    private Instant occupiedSince;

    private Instant freedAt;

    @Column(name = "state_version", nullable = false)
    private long stateVersion;

    protected ParkingSession() {
    }

    public ParkingSession(
            String sessionId,
            String spotId,
            Instant occupiedSince,
            long stateVersion) {

        this.sessionId = sessionId;
        this.spotId = spotId;
        this.occupiedSince = occupiedSince;
        this.stateVersion = stateVersion;
    }

    public boolean isOpen() {
        return freedAt == null && occupiedSince != null;
    }

    public void close(Instant freedAt, long stateVersion) {

        if (occupiedSince != null
                && freedAt.isBefore(occupiedSince)) {

            throw new IllegalArgumentException(
                "Date de liberation invalide"
            );
        }

        this.freedAt = freedAt;
        this.stateVersion = stateVersion;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getSpotId() {
        return spotId;
    }

    public Instant getOccupiedSince() {
        return occupiedSince;
    }

    public Instant getFreedAt() {
        return freedAt;
    }

    public long getStateVersion() {
        return stateVersion;
    }
}