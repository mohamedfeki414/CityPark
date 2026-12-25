package com.citypark.gateway.config;

import org.springframework.beans.factory.annotation.Value;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RoutesConfig {

    @Bean
    public RouteLocator cityParkRoutes(
            RouteLocatorBuilder builder,

            @Value("${citypark.services.ingestion-url}")
            String ingestionUrl,

            @Value("${citypark.services.spot-url}")
            String spotUrl,

            @Value("${citypark.services.alert-url}")
            String alertUrl) {

        return builder.routes()

            // Route vers Ingestion Service
            .route("ingestion-service", r -> r
                .path(
                    "/api/readings",
                    "/api/readings/**",
                    "/api/sensors",
                    "/api/sensors/**"
                )
                .uri(ingestionUrl))

            // Route vers Spot Status Service
            .route("spot-status-service", r -> r
                .path(
                    "/api/spots",
                    "/api/spots/**"
                )
                .uri(spotUrl))

            // Route vers Alert Service
            .route("alert-service", r -> r
                .path(
                    "/api/alerts",
                    "/api/alerts/**"
                )
                .uri(alertUrl))

            .build();
    }
}