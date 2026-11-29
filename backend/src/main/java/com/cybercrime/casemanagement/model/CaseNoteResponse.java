package com.cybercrime.casemanagement.model;

public record CaseNoteResponse(long id, String caseReference, String noteType, String body,
                               long authorId, String authorName, String createdAt) { }
