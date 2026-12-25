package com.citypark.ingestion.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.citypark.ingestion.entity.OutboxEvent;

public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent>
        findTop100ByPublishedAtIsNullOrderByCreatedAtAscIdAsc();
}