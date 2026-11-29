package com.cybercrime.casemanagement.service;

import com.cybercrime.casemanagement.dao.UserRepository;
import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.model.CredentialAccount;
import com.cybercrime.casemanagement.model.StaffAccountResponse;
import com.cybercrime.casemanagement.model.StaffProvisionRequest;
import com.cybercrime.casemanagement.model.UserRole;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public final class AuthService {
    private static final int ITERATIONS = 310_000;
    private static final int HASH_BITS = 256;
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]{1,64}@[^\\s@]{1,190}$");
    private static final SecureRandom RANDOM = new SecureRandom();
    private final UserRepository users;

    public AuthService(UserRepository users) {
        this.users = users;
    }

    public AuthenticatedUser registerComplainant(String rawEmail, String rawPassword, String rawName)
            throws SQLException {
        String email = normalizeEmail(rawEmail);
        String name = rawName == null ? "" : rawName.strip();
        if (name.isBlank() || name.length() > 160) {
            throw new ApiException(400, "INVALID_NAME", "Enter a name between 1 and 160 characters.");
        }
        validatePassword(rawPassword);
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] hash = derive(rawPassword.toCharArray(), salt, ITERATIONS);
        try {
            return users.createComplainant(email, name, salt, hash, ITERATIONS);
        } catch (SQLException exception) {
            if ("23000".equals(exception.getSQLState())) {
                throw new ApiException(409, "EMAIL_IN_USE", "An account with that email already exists.");
            }
            throw exception;
        } finally {
            java.util.Arrays.fill(hash, (byte) 0);
            java.util.Arrays.fill(salt, (byte) 0);
        }
    }

    public Optional<AuthenticatedUser> authenticate(String rawEmail, String rawPassword) throws SQLException {
        String email;
        try {
            email = normalizeEmail(rawEmail);
        } catch (ApiException exception) {
            return Optional.empty();
        }
        if (rawPassword == null || rawPassword.length() > 256) return Optional.empty();
        Optional<CredentialAccount> account = users.findByEmail(email);
        if (account.isEmpty()) return Optional.empty();
        CredentialAccount stored = account.get();
        byte[] calculated = derive(rawPassword.toCharArray(), stored.salt(), stored.iterations());
        boolean matches = MessageDigest.isEqual(calculated, stored.passwordHash());
        java.util.Arrays.fill(calculated, (byte) 0);
        return matches ? Optional.of(stored.user()) : Optional.empty();
    }

    public AuthenticatedUser provisionStaff(StaffProvisionRequest request, AuthenticatedUser actor) throws SQLException {
        if (actor.role() != UserRole.ADMINISTRATOR) throw new ApiException(403, "FORBIDDEN", "Administrator access is required.");
        if (request == null || request.role() == null || request.role() == UserRole.COMPLAINANT) {
            throw new ApiException(400, "INVALID_ROLE", "Choose an investigator, forensic analyst, or administrator role.");
        }
        String email = normalizeEmail(request.email());
        String name = request.displayName() == null ? "" : request.displayName().strip();
        if (name.isBlank() || name.length() > 160) throw new ApiException(400, "INVALID_NAME", "Enter a name between 1 and 160 characters.");
        String team = normalizeTeam(request.teamCode(), request.role());
        validatePassword(request.password());
        byte[] salt = new byte[16]; RANDOM.nextBytes(salt);
        byte[] hash = derive(request.password().toCharArray(), salt, ITERATIONS);
        try { return users.createStaff(email, name, request.role(), team, salt, hash, ITERATIONS, actor.id()); }
        catch (SQLException exception) {
            if ("23000".equals(exception.getSQLState())) throw new ApiException(409, "EMAIL_IN_USE", "An account with that email already exists.");
            throw exception;
        } finally { java.util.Arrays.fill(hash, (byte) 0); java.util.Arrays.fill(salt, (byte) 0); }
    }

    public java.util.List<StaffAccountResponse> listStaff(AuthenticatedUser actor) throws SQLException {
        if (actor.role() != UserRole.ADMINISTRATOR) throw new ApiException(403, "FORBIDDEN", "Administrator access is required.");
        return users.listStaff();
    }

    public AuthenticatedUser changePassword(AuthenticatedUser actor, String currentPassword, String newPassword) throws SQLException {
        Optional<AuthenticatedUser> verified = authenticate(actor.email(), currentPassword);
        if (verified.isEmpty() || verified.get().id() != actor.id()) throw new ApiException(400, "CURRENT_PASSWORD_INCORRECT", "Current password is incorrect.");
        validatePassword(newPassword);
        if (java.security.MessageDigest.isEqual(currentPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                newPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw new ApiException(400, "PASSWORD_UNCHANGED", "Choose a password different from the temporary password.");
        }
        byte[] salt = new byte[16]; RANDOM.nextBytes(salt);
        byte[] hash = derive(newPassword.toCharArray(), salt, ITERATIONS);
        try {
            users.updatePassword(actor.id(), salt, hash, ITERATIONS);
            return new AuthenticatedUser(actor.id(), actor.email(), actor.displayName(), actor.role(), actor.teamCode(), false);
        } finally { java.util.Arrays.fill(hash, (byte) 0); java.util.Arrays.fill(salt, (byte) 0); }
    }

    private String normalizeTeam(String rawTeam, UserRole role) {
        if (role == UserRole.ADMINISTRATOR) {
            if (rawTeam != null && !rawTeam.isBlank()) throw new ApiException(400, "INVALID_TEAM", "Independent administrators do not belong to a response team.");
            return null;
        }
        String team = rawTeam == null ? "" : rawTeam.strip().toUpperCase(Locale.ROOT).replace(' ', '_');
        if (!java.util.Set.of("TEAM_1", "TEAM_2", "TEAM_3", "TEAM_4").contains(team)) {
            throw new ApiException(400, "INVALID_TEAM", "Select Team 1, Team 2, Team 3, or Team 4.");
        }
        return team;
    }

    private String normalizeEmail(String email) {
        String normalized = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > 254 || !EMAIL.matcher(normalized).matches()) {
            throw new ApiException(400, "INVALID_EMAIL", "Enter a valid email address.");
        }
        return normalized;
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 12 || password.length() > 128) {
            throw new ApiException(400, "INVALID_PASSWORD", "Password must be between 12 and 128 characters.");
        }
    }

    private byte[] derive(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BITS);
        java.util.Arrays.fill(password, '\0');
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Password hashing is unavailable", exception);
        } finally {
            spec.clearPassword();
        }
    }
}
