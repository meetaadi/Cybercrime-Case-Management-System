package com.cybercrime.casemanagement.model;

public record CredentialAccount(AuthenticatedUser user, byte[] salt, byte[] passwordHash, int iterations) {
    public CredentialAccount {
        salt = salt.clone();
        passwordHash = passwordHash.clone();
    }

    @Override public byte[] salt() { return salt.clone(); }
    @Override public byte[] passwordHash() { return passwordHash.clone(); }
}
