package com.cybercrime.casemanagement.model;

public record ForensicAnalysisResponse(String id, String caseReference, long analystId,
                                       String analystName, String observation, String interpretation,
                                       String conclusion, String toolName, String toolVersion,
                                       String workflowStatus, String createdAt, String submittedAt,
                                       String reviewerName, String reviewNote) { }
