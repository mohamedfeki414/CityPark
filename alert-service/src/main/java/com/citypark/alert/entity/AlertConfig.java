package com.citypark.alert.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "alert_config")
public class AlertConfig {

    @Id
    private Long id;

    @Column(nullable = false)
    private long thresholdSeconds;

    protected AlertConfig() {
    }

    public AlertConfig(long thresholdSeconds) {
        this.id = 1L;
        this.thresholdSeconds = thresholdSeconds;
    }

    public long getThresholdSeconds() {
        return thresholdSeconds;
    }
}