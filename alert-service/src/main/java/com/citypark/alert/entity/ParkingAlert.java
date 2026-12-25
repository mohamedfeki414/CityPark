package com.citypark.alert.entity;

import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(
    name = "alerts",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_alert_session_type",
            columnNames = {"session_id", "alert_type"}
        )
    }
)
public class ParkingAlert {

    public enum Status {
        OPEN, ACKNOWLEDGED, CLOSED
    }

    @Id
    @Column(length = 36)
    private String alertId;

    @Column(name = "session_id", nullable = false, length = 36)
    private String sessionId;

    @Column(nullable = false, length = 100)
    private String spotId;

    @Column(name = "alert_type", nullable = false)
    private String type = "OVERSTAY";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.OPEN;

    @Column(nullable = false)
    private long thresholdSeconds;

    @Column(nullable = false)
    private long durationSeconds;

    @Column(nullable = false)
    private Instant detectedAt;

    private Instant closedAt;

    protected ParkingAlert() {
    }

    public ParkingAlert(
            String alertId,
            String sessionId,
            String spotId,
            long thresholdSeconds,
            long durationSeconds,
            Instant detectedAt) {

        this.alertId = alertId;
        this.sessionId = sessionId;
        this.spotId = spotId;
        this.thresholdSeconds = thresholdSeconds;
        this.durationSeconds = durationSeconds;
        this.detectedAt = detectedAt;
    }

    public void acknowledge() {
        if (status == Status.OPEN) {
            status = Status.ACKNOWLEDGED;
        }
    }

    public void close(Instant time) {
        this.status = Status.CLOSED;
        this.closedAt = time;
    }

    public String getAlertId() {
        return alertId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getSpotId() {
        return spotId;
    }

    public String getType() {
        return type;
    }

    public Status getStatus() {
        return status;
    }

    public long getThresholdSeconds() {
        return thresholdSeconds;
    }

    public long getDurationSeconds() {
        return durationSeconds;
    }

    public Instant getDetectedAt() {
        return detectedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }
}