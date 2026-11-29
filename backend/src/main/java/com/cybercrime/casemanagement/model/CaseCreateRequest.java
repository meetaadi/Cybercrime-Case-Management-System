package com.cybercrime.casemanagement.model;

public record CaseCreateRequest(String categoryCode, String title, String description, String jurisdictionCode) { }
