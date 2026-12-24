package com.citypark.ingestion.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "sensors")
public class Sensor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String sensorId;

    @Column(nullable = false, unique = true, length = 100)
    private String spotId;

    @Column(nullable = false, length = 50)
    private String sensorType;

    protected Sensor() {
    }

    public Sensor(String sensorId, String spotId, String sensorType) {
        this.sensorId = sensorId;
        this.spotId = spotId;
        this.sensorType = sensorType;
    }

    public Long getId() {
        return id;
    }

    public String getSensorId() {
        return sensorId;
    }

    public String getSpotId() {
        return spotId;
    }

    public String getSensorType() {
        return sensorType;
    }
}