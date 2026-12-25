package com.citypark.ingestion.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.citypark.ingestion.entity.Sensor;

public interface SensorRepository
        extends JpaRepository<Sensor, Long> {

    Optional<Sensor> findBySensorId(String sensorId);

    boolean existsBySensorId(String sensorId);

    boolean existsBySpotId(String spotId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Sensor s WHERE s.sensorId = :sensorId")
    Optional<Sensor> findForUpdate(
        @Param("sensorId") String sensorId
    );
}