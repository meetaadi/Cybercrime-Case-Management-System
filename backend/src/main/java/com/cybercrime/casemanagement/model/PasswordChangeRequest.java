package com.cybercrime.casemanagement.model;

public record PasswordChangeRequest(String currentPassword, String newPassword) { }
