package com.citypark.alert.dto;

import jakarta.validation.constraints.NotBlank;

public record AlertUpdate(

    @NotBlank
    String status

) {
}