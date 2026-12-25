package com.citypark.ingestion.entity;

import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(
    name = "sensor_readings",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_sensor_reading",
            columnNames = {"sensor_id", "reading_id"}
        )
    }
)
public class SensorReading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reading_id", nullable = false, length = 100)
    private String readingId;

    @Column(name = "sensor_id", nullable = false, length = 100)
    private String sensorId;

    @Column(nullable = false, length = 100)
    private String spotId;

    @Column(nullable = false)
    private boolean occupied;

    @Column(nullable = false)
    private Instant measuredAt;

    @Column(nullable = false)
    private Instant receivedAt;

    @Column(nullable = false)
    private long sensorEpoch;

    @Column(name = "sequence_number", nullable = false)
    private long sequence;

    @Column(nullable = false, unique = true, length = 36)
    private String eventId;

    protected SensorReading() {
    }

    public SensorReading(
            String readingId,
            String sensorId,
            String spotId,
            boolean occupied,
            Instant measuredAt,
            Instant receivedAt,
            long sensorEpoch,
            long sequence,
            String eventId) {

        this.readingId = readingId;
        this.sensorId = sensorId;
        this.spotId = spotId;
        this.occupied = occupied;
        this.measuredAt = measuredAt;
        this.receivedAt = receivedAt;
        this.sensorEpoch = sensorEpoch;
        this.sequence = sequence;
        this.eventId = eventId;
    }

    public Long getId() {
        return id;
    }

    public String getReadingId() {
        return readingId;
    }

    public String getSensorId() {
        return sensorId;
    }

    public String getSpotId() {
        return spotId;
    }

    public boolean isOccupied() {
        return occupied;
    }

    public Instant getMeasuredAt() {
        return measuredAt;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public long getSensorEpoch() {
        return sensorEpoch;
    }

    public long getSequence() {
        return sequence;
    }

    public String getEventId() {
        return eventId;
    }
}