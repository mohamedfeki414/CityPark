package com.citypark.alert.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.citypark.alert.entity.AlertConfig;

public interface AlertConfigRepository
        extends JpaRepository<AlertConfig, Long> {
}