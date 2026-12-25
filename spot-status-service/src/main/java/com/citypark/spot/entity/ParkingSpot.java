package com.citypark.spot.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.*;

@Entity
@Table(name = "parking_spots")
public class ParkingSpot {

    public enum Status {
        UNKNOWN, FREE, OCCUPIED
    }

    @Id
    @Column(length = 100)
    private String spotId;

    @Column(length = 100)
    private String sensorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.UNKNOWN;

    @Column(precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(precision = 9, scale = 6)
    private BigDecimal longitude;

    private Instant lastMeasuredAt;

    private Instant lastReceivedAt;

    private Instant lastUpdatedAt;

    private long lastEpoch = -1;

    private long lastSequence = -1;

    private long stateVersion = 0;

    @Column(length = 36)
    private String sessionId;

    protected ParkingSpot() {
    }

    public ParkingSpot(String spotId) {
        this.spotId = spotId;
    }

    public boolean isNewer(
            long epoch,
            long sequence,
            Instant measuredAt) {

        if (lastMeasuredAt == null) {
            return true;
        }

        if (measuredAt.isBefore(lastMeasuredAt)) {
            return false;
        }

        return epoch > lastEpoch
            || (epoch == lastEpoch && sequence > lastSequence);
    }

    public void updateReading(
            String sensorId,
            boolean occupied,
            long epoch,
            long sequence,
            Instant measuredAt,
            Instant receivedAt) {

        Status newStatus = occupied
                ? Status.OCCUPIED
                : Status.FREE;

        if (status != newStatus) {

            stateVersion++;

            if (occupied) {
                sessionId = UUID.randomUUID().toString();
            } else {
                sessionId = null;
            }
        }

        this.sensorId = sensorId;
        this.status = newStatus;
        this.lastEpoch = epoch;
        this.lastSequence = sequence;
        this.lastMeasuredAt = measuredAt;
        this.lastReceivedAt = receivedAt;
        this.lastUpdatedAt = Instant.now();
    }

    public void setCoordinates(
            BigDecimal latitude,
            BigDecimal longitude) {

        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getSpotId() {
        return spotId;
    }

    public String getSensorId() {
        return sensorId;
    }

    public Status getStatus() {
        return status;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public Instant getLastMeasuredAt() {
        return lastMeasuredAt;
    }

    public Instant getLastReceivedAt() {
        return lastReceivedAt;
    }

    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public long getLastEpoch() {
        return lastEpoch;
    }

    public long getLastSequence() {
        return lastSequence;
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public String getSessionId() {
        return sessionId;
    }
}