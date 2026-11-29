package com.cybercrime.casemanagement.model;

public record AdminCaseResponse(long id, String publicReference, String categoryCode, String title,
                                String description, String jurisdictionCode, CaseStatus status,
                                long createdBy, String createdAt,
                                Long investigatorId, String investigatorName,
                                Long forensicAnalystId, String forensicAnalystName) { }
