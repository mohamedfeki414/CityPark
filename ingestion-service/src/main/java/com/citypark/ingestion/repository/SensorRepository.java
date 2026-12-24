package com.citypark.ingestion.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.citypark.ingestion.entity.Sensor;

public interface SensorRepository
        extends JpaRepository<Sensor, Long> {

    Optional<Sensor> findBySensorId(String sensorId);

    boolean existsBySensorId(String sensorId);

    boolean existsBySpotId(String spotId);
}