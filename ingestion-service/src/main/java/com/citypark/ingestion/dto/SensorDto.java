package com.citypark.ingestion.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SensorDto(

    @NotBlank
    @Size(max = 100)
    String sensorId,

    @NotBlank
    @Size(max = 100)
    String spotId,

    @NotBlank
    @Size(max = 50)
    String sensorType

) {
}