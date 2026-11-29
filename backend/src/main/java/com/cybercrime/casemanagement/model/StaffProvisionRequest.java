package com.cybercrime.casemanagement.model;

public record StaffProvisionRequest(String email, String displayName, UserRole role,
                                   String teamCode, String password) { }
