package com.citypark.alert.repository;

import org.springframework.data.jpa.repository.JpaRepository;


import com.citypark.alert.entity.ProcessedEvent;

public interface ProcessedEventRepository
        extends JpaRepository<ProcessedEvent, String> {
}