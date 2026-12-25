package com.citypark.spot.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.citypark.spot.entity.OutboxEvent;

public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent>
        findTop100ByPublishedAtIsNullOrderByCreatedAtAscIdAsc();
}