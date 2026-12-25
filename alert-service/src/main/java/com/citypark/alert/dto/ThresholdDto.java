package com.citypark.alert.dto;

import jakarta.validation.constraints.*;

public record ThresholdDto(

    @NotNull
    @Positive
    Long thresholdSeconds

) {
}