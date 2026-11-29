package com.cybercrime.casemanagement.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Creates JDBC connections using local properties with environment-variable overrides. */
public final class DatabaseConnectionFactory {
    private final String jdbcUrl;
    private final String username;
    private final String password;

    public DatabaseConnectionFactory(String jdbcUrl, String username, String password) {
        this.jdbcUrl = require(jdbcUrl, "DB_URL");
        this.username = require(username, "DB_USERNAME");
        this.password = require(password, "DB_PASSWORD");
        if (!this.jdbcUrl.startsWith("jdbc:mysql:")) {
            throw new IllegalArgumentException("DB_URL must use the MySQL JDBC scheme");
        }
    }

    public static DatabaseConnectionFactory fromConfiguration() {
        Properties localConfig = loadLocalConfig();
        return new DatabaseConnectionFactory(
                setting("DB_URL", localConfig),
                setting("DB_USERNAME", localConfig),
                setting("DB_PASSWORD", localConfig));
    }

    public Connection openConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException exception) {
            throw new SQLException("MySQL JDBC driver is not available to the web application", exception);
        }
        return DriverManager.getConnection(jdbcUrl, username, password);
    }

    private static String require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be provided through deployment configuration");
        }
        return value;
    }

    private static String setting(String name, Properties localConfig) {
        String environmentValue = System.getenv(name);
        if (environmentValue != null && !environmentValue.isBlank()) {
            return environmentValue;
        }
        return localConfig.getProperty(name);
    }

    private static Properties loadLocalConfig() {
        Properties properties = new Properties();
        String configuredPath = System.getProperty("db.config.path", "local-db.properties");
        Path path = Path.of(configuredPath);
        if (!Files.isRegularFile(path)) {
            return properties;
        }
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            return properties;
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read local database configuration at " + path, exception);
        }
    }
}
