package com.cybercrime.casemanagement.model;

public record StaffAccountResponse(long id, String email, String displayName, UserRole role,
                                   String teamCode, String accountStatus) { }
