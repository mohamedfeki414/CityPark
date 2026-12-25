package com.citypark.spot.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import com.citypark.spot.entity.ParkingSpot;

public interface ParkingSpotRepository
        extends JpaRepository<ParkingSpot, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ParkingSpot p WHERE p.spotId = :spotId")
    Optional<ParkingSpot> findForUpdate(
        @Param("spotId") String spotId
    );
}