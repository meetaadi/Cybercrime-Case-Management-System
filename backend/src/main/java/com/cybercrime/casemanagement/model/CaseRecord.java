package com.cybercrime.casemanagement.model;

import java.time.Instant;

public record CaseRecord(
        long id,
        String publicReference,
        String categoryCode,
        String title,
        String description,
        String jurisdictionCode,
        CaseStatus status,
        long createdBy,
        Instant createdAt) {

    public CaseRecord {
        if (id < 0) {
            throw new IllegalArgumentException("Case id cannot be negative");
        }
        requireText(publicReference, "publicReference");
        requireText(categoryCode, "categoryCode");
        requireText(title, "title");
        requireText(description, "description");
        if (status == null) {
            throw new IllegalArgumentException("status is required");
        }
        if (createdBy < 1) {
            throw new IllegalArgumentException("createdBy must identify a persisted user");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt is required");
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }
}
