package com.citypark.spot.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.citypark.spot.entity.ProcessedEvent;

public interface ProcessedEventRepository
        extends JpaRepository<ProcessedEvent, String> {
}