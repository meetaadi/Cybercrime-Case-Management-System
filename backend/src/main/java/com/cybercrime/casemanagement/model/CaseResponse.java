package com.cybercrime.casemanagement.model;

public record CaseResponse(long id, String publicReference, String categoryCode, String title,
                           String description, String jurisdictionCode, CaseStatus status,
                           long createdBy, String createdAt) {
    public static CaseResponse from(CaseRecord record) {
        return new CaseResponse(record.id(), record.publicReference(), record.categoryCode(), record.title(),
                record.description(), record.jurisdictionCode(), record.status(), record.createdBy(), record.createdAt().toString());
    }
}
