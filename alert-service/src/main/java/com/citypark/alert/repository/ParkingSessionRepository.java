package com.citypark.alert.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.*;

import com.citypark.alert.entity.ParkingSession;

public interface ParkingSessionRepository
        extends JpaRepository<ParkingSession, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ParkingSession>
        findTopBySpotIdOrderByStateVersionDesc(String spotId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT s FROM ParkingSession s
        WHERE s.freedAt IS NULL
          AND s.occupiedSince IS NOT NULL
        """)
    List<ParkingSession> findOpenSessions();
}