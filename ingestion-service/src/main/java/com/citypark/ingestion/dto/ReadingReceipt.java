package com.citypark.ingestion.dto;

public record ReadingReceipt(
    String eventId,
    String readingId,
    String status
) {
}