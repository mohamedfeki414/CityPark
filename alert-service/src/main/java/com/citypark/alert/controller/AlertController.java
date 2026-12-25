package com.citypark.alert.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import com.citypark.alert.dto.*;
import com.citypark.alert.service.AlertService;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public List<AlertDto> findAll() {
        return alertService.findAll();
    }

    @GetMapping("/config")
    public ThresholdDto getConfig() {
        return alertService.getConfig();
    }

    @PutMapping("/config")
    public ThresholdDto updateConfig(
            @Valid @RequestBody ThresholdDto dto) {

        return alertService.updateConfig(dto);
    }

    @PatchMapping("/{id}")
    public AlertDto acknowledge(
            @PathVariable("id") String id,
            @Valid @RequestBody AlertUpdate dto) {

        return alertService.acknowledge(id, dto);
    }
}