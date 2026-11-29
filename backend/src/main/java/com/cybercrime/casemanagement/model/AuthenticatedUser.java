package com.cybercrime.casemanagement.model;

public record AuthenticatedUser(long id, String email, String displayName, UserRole role,
                                String teamCode, boolean mustChangePassword)
        implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    public AuthenticatedUser {
        if (id < 1 || email == null || displayName == null || role == null) {
            throw new IllegalArgumentException("Authenticated user fields are required");
        }
    }
}
