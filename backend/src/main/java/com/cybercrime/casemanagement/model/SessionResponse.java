package com.cybercrime.casemanagement.model;

public record SessionResponse(long id, String email, String displayName, UserRole role,
                              String teamCode, boolean mustChangePassword, String csrfToken) { }
