package com.cybercrime.casemanagement.model;

public record EvidenceResponse(String id, String caseReference, String evidenceType,
                               String description, String sourceReference,
                               String acquisitionMethod, String authorityBasis,
                               long collectedBy, String collectorName, String collectedAt,
                               String collectedTimezone, String originalFilename,
                               String mediaType, Long byteLength, String hashAlgorithm,
                               String hashValue, String status, String createdAt) { }
