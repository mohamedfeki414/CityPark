package com.citypark.ingestion.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.citypark.ingestion.entity.SensorReading;

public interface SensorReadingRepository
        extends JpaRepository<SensorReading, Long> {

    Optional<SensorReading> findBySensorIdAndReadingId(
        String sensorId,
        String readingId
    );
}