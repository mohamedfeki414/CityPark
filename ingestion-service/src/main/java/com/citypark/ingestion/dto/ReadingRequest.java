package com.citypark.ingestion.dto;

import java.time.Instant;

import jakarta.validation.constraints.*;

public record ReadingRequest(

    @NotBlank
    @Size(max = 100)
    String readingId,

    @NotBlank
    @Size(max = 100)
    String sensorId,

    @NotNull
    Boolean occupied,

    @NotNull
    @PastOrPresent
    Instant measuredAt,

    @NotNull
    @PositiveOrZero
    Long sensorEpoch,

    @NotNull
    @PositiveOrZero
    Long sequence

) {
}