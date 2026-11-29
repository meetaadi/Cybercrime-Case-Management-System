package com.cybercrime.casemanagement.model;

public record EvidenceCreateRequest(String evidenceType, String description, String sourceReference,
                                    String acquisitionMethod, String authorityBasis,
                                    String collectedAt, String collectedTimezone,
                                    String hashAlgorithm, String hashValue) { }
