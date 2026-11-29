package com.cybercrime.casemanagement.dao;

import com.cybercrime.casemanagement.model.AuthenticatedUser;
import com.cybercrime.casemanagement.model.CredentialAccount;
import com.cybercrime.casemanagement.model.UserRole;
import com.cybercrime.casemanagement.model.StaffAccountResponse;
import com.cybercrime.casemanagement.util.DatabaseConnectionFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

public final class UserRepository {
    private final DatabaseConnectionFactory connections;

    public UserRepository(DatabaseConnectionFactory connections) {
        this.connections = connections;
    }

    public Optional<CredentialAccount> findByEmail(String email) throws SQLException {
        String sql = "SELECT user_id, login_email, display_name, role_code, account_status, "
                + "password_salt, password_hash, password_iterations, team_code, must_change_password "
                + "FROM app_user WHERE login_email = ?";
        try (Connection connection = connections.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next() || rows.getBytes("password_salt") == null) return Optional.empty();
                if (!"ACTIVE".equals(rows.getString("account_status"))) return Optional.empty();
                AuthenticatedUser user = new AuthenticatedUser(rows.getLong("user_id"), rows.getString("login_email"),
                        rows.getString("display_name"), UserRole.valueOf(rows.getString("role_code")),
                        rows.getString("team_code"), rows.getBoolean("must_change_password"));
                return Optional.of(new CredentialAccount(user, rows.getBytes("password_salt"),
                        rows.getBytes("password_hash"), rows.getInt("password_iterations")));
            }
        }
    }

    public AuthenticatedUser createComplainant(String email, String displayName, byte[] salt,
                                                 byte[] passwordHash, int iterations) throws SQLException {
        String sql = "INSERT INTO app_user (public_id, display_name, role_code, account_status, login_email, "
                + "password_salt, password_hash, password_iterations, must_change_password) "
                + "VALUES (?, ?, 'COMPLAINANT', 'ACTIVE', ?, ?, ?, ?, FALSE)";
        byte[] publicId = HexFormat.of().parseHex(UUID.randomUUID().toString().replace("-", ""));
        try (Connection connection = connections.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setBytes(1, publicId);
            statement.setString(2, displayName);
            statement.setString(3, email);
            statement.setBytes(4, salt);
            statement.setBytes(5, passwordHash);
            statement.setInt(6, iterations);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Database did not return the new account id");
                return new AuthenticatedUser(keys.getLong(1), email, displayName, UserRole.COMPLAINANT, null, false);
            }
        }
    }

    public AuthenticatedUser createStaff(String email, String displayName, UserRole role, String teamCode,
                                         byte[] salt, byte[] hash, int iterations, long createdBy) throws SQLException {
        String sql = "INSERT INTO app_user (public_id, display_name, role_code, account_status, login_email, "
                + "password_salt, password_hash, password_iterations, team_code, must_change_password) "
                + "VALUES (?, ?, ?, 'ACTIVE', ?, ?, ?, ?, ?, TRUE)";
        byte[] publicId = java.util.HexFormat.of().parseHex(java.util.UUID.randomUUID().toString().replace("-", ""));
        try (Connection connection = connections.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setBytes(1, publicId);
                statement.setString(2, displayName);
                statement.setString(3, role.name());
                statement.setString(4, email);
                statement.setBytes(5, salt);
                statement.setBytes(6, hash);
                statement.setInt(7, iterations);
                if (teamCode == null) statement.setNull(8, java.sql.Types.VARCHAR);
                else statement.setString(8, teamCode);
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Database did not return the new staff account id");
                    long staffId=keys.getLong(1);
                    try(PreparedStatement audit=connection.prepareStatement("INSERT INTO audit_event(actor_id,event_type,details) VALUES (?,'STAFF_ACCOUNT_CREATED',JSON_OBJECT('staffId',?,'role',?,'teamCode',?))")){
                        audit.setLong(1,createdBy);audit.setLong(2,staffId);audit.setString(3,role.name());audit.setString(4,teamCode);audit.executeUpdate();
                    }
                    connection.commit();
                    return new AuthenticatedUser(staffId, email, displayName, role, teamCode, true);
                }
            } catch(SQLException exception){connection.rollback();throw exception;} finally {connection.setAutoCommit(true);}
        }
    }

    public java.util.List<StaffAccountResponse> listStaff() throws SQLException {
        String sql = "SELECT user_id, login_email, display_name, role_code, team_code, account_status "
                + "FROM app_user WHERE role_code <> 'COMPLAINANT' ORDER BY team_code, role_code, display_name";
        try (Connection connection = connections.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            java.util.List<StaffAccountResponse> result = new java.util.ArrayList<>();
            while (rows.next()) result.add(new StaffAccountResponse(rows.getLong("user_id"),
                    rows.getString("login_email"), rows.getString("display_name"),
                    UserRole.valueOf(rows.getString("role_code")), rows.getString("team_code"),
                    rows.getString("account_status")));
            return java.util.List.copyOf(result);
        }
    }

    public boolean isActiveStaff(long userId, UserRole role) throws SQLException {
        String sql = "SELECT 1 FROM app_user WHERE user_id = ? AND role_code = ? AND account_status = 'ACTIVE'";
        try (Connection connection = connections.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, role.name());
            try (ResultSet rows = statement.executeQuery()) { return rows.next(); }
        }
    }

    public void updatePassword(long userId, byte[] salt, byte[] hash, int iterations) throws SQLException {
        String sql = "UPDATE app_user SET password_salt = ?, password_hash = ?, password_iterations = ?, "
                + "must_change_password = FALSE WHERE user_id = ? AND account_status = 'ACTIVE'";
        try (Connection connection = connections.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setBytes(1, salt);statement.setBytes(2, hash);statement.setInt(3, iterations);statement.setLong(4, userId);
                if (statement.executeUpdate() != 1) throw new SQLException("Account password was not updated");
                try(PreparedStatement audit=connection.prepareStatement("INSERT INTO audit_event(actor_id,event_type) VALUES (?,'PASSWORD_CHANGED')")){audit.setLong(1,userId);audit.executeUpdate();}
                connection.commit();
            } catch(SQLException exception){connection.rollback();throw exception;} finally {connection.setAutoCommit(true);}
        }
    }
}
