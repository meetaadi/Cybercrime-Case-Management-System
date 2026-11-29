package com.cybercrime.casemanagement.model;

public record AssignmentRequest(Long investigatorId, Long forensicAnalystId, String reason) { }
