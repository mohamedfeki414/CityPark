package com.citypark.spot.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.*;

public record SpotRequest(

    @NotBlank
    @Size(max = 100)
    String spotId,

    @NotNull
    @DecimalMin("-90")
    @DecimalMax("90")
    @Digits(integer = 3, fraction = 6)
    BigDecimal latitude,

    @NotNull
    @DecimalMin("-180")
    @DecimalMax("180")
    @Digits(integer = 3, fraction = 6)
    BigDecimal longitude

) {
}