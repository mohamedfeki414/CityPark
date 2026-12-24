package com.citypark.ingestion.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.citypark.ingestion.dto.SensorDto;
import com.citypark.ingestion.service.SensorService;

@RestController
@RequestMapping("/api/sensors")
public class SensorController {

    private final SensorService sensorService;

    public SensorController(SensorService sensorService) {
        this.sensorService = sensorService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SensorDto register(@Valid @RequestBody SensorDto dto) {
        return sensorService.register(dto);
    }

    @GetMapping
    public List<SensorDto> findAll() {
        return sensorService.findAll();
    }
}