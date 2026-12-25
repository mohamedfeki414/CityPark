package com.citypark.ingestion.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.citypark.ingestion.dto.ReadingRequest;
import com.citypark.ingestion.dto.ReadingReceipt;

import com.citypark.ingestion.service.ReadingService;

@RestController
@RequestMapping("/api/readings")
public class ReadingController {

    private final ReadingService readingService;

    public ReadingController(ReadingService readingService) {
        this.readingService = readingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ReadingReceipt receive(
            @Valid @RequestBody ReadingRequest request) {

        return readingService.receive(request);
    }
}