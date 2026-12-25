package com.citypark.alert.repository;

import java.util.List;


import org.springframework.data.jpa.repository.JpaRepository;

import com.citypark.alert.entity.OutboxEvent;

public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent>
        findTop100ByPublishedAtIsNullOrderByCreatedAtAscIdAsc();
}