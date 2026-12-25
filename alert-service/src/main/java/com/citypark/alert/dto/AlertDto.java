package com.citypark.alert.dto;

import java.time.Instant;

public record AlertDto(

    String alertId,
    String sessionId,
    String spotId,
    String type,
    String status,
    long thresholdSeconds,
    long durationSeconds,
    Instant detectedAt,
    Instant closedAt

) {
}