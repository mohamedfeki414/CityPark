package com.citypark.spot.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import com.citypark.spot.dto.SpotDto;
import com.citypark.spot.dto.SpotRequest;
import com.citypark.spot.service.SpotService;

@RestController
@RequestMapping("/api/spots")
public class SpotController {

    private final SpotService spotService;

    public SpotController(SpotService spotService) {
        this.spotService = spotService;
    }

    @GetMapping
    public List<SpotDto> findAll() {
        return spotService.findAll();
    }

    @GetMapping("/{spotId}")
    public SpotDto findById(
            @PathVariable("spotId") String spotId) {

        return spotService.findById(spotId);
    }

    @PostMapping
    public SpotDto register(
            @Valid @RequestBody SpotRequest request) {

        return spotService.register(request);
    }
}