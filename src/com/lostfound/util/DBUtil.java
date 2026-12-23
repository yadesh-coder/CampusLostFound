package com.lostfound.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Legacy JDBC connection utility.
 * Configure database settings using environment variables before running:
 * - DB_URL (optional; defaults to jdbc:oracle:thin:@localhost:1521:XE)
 * - DB_USERNAME (required)
 * - DB_PASSWORD (required)
 */
public class DBUtil {

    private static final String DEFAULT_URL =
            "jdbc:oracle:thin:@localhost:1521:XE";

    public static Connection getConnection() throws SQLException {
        String rawUrl = System.getenv("DB_URL");
        String url = (rawUrl == null || rawUrl.isBlank()) ? DEFAULT_URL : rawUrl.trim();
        String username = requireNonBlankEnv("DB_USERNAME");
        String password = requireNonEmptyEnv("DB_PASSWORD");
        return DriverManager.getConnection(url, username, password);
    }

    private static String requireNonBlankEnv(String name) throws SQLException {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new SQLException(
                    "Missing required database environment variable: " + name
                            + ". Set DB_USERNAME and DB_PASSWORD (and optionally DB_URL) before running.");
        }
        return value.trim();
    }

    private static String requireNonEmptyEnv(String name) throws SQLException {
        String value = System.getenv(name);
        if (value == null || value.isEmpty()) {
            throw new SQLException(
                    "Missing required database environment variable: " + name
                            + ". Set DB_USERNAME and DB_PASSWORD (and optionally DB_URL) before running.");
        }
        return value;
    }
}
