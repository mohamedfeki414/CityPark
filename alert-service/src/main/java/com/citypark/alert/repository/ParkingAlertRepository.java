package com.citypark.alert.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.citypark.alert.entity.ParkingAlert;

public interface ParkingAlertRepository
        extends JpaRepository<ParkingAlert, String> {

    Optional<ParkingAlert> findBySessionIdAndType(
        String sessionId,
        String type
    );
}