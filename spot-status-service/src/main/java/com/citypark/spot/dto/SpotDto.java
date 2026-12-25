package com.citypark.spot.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record SpotDto(

    String spotId,
    String sensorId,
    String status,
    BigDecimal latitude,
    BigDecimal longitude,
    Instant lastMeasuredAt,
    Instant lastUpdatedAt,
    long stateVersion,
    String sessionId,
    boolean fresh

) {
}