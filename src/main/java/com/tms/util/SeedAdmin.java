package com.tms.util;

import com.tms.config.Database;

import java.io.Console;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;

public final class SeedAdmin {
    private SeedAdmin() {}

    public static void main(String[] args) {
        Console console = System.console();
        if (console == null) {
            System.err.println("Run the TMS Initial Account launcher from a Windows terminal.");
            return;
        }

        try (Connection connection = Database.openConnection()) {
            String username = console.readLine("New administrator username: ");
            if (username == null) return;
            char[] password = console.readPassword("New application password (at least 12 characters): ");
            char[] confirmation = console.readPassword("Confirm application password: ");
            try {
                if (password == null || confirmation == null || !Arrays.equals(password, confirmation)) {
                    throw new IllegalArgumentException("Passwords did not match.");
                }
                createInitialAdmin(connection, username, password);
                console.printf("Initial administrator created. Open TMS (Beta) and sign in.%n");
            } finally {
                if (password != null) Arrays.fill(password, '\0');
                if (confirmation != null) Arrays.fill(confirmation, '\0');
            }
        } catch (IllegalArgumentException error) {
            console.printf("%s%n", error.getMessage());
        } catch (SQLException error) {
            console.printf("Account setup failed. Check your MySQL configuration and apply all bundled SQL scripts.%n");
            console.printf("MySQL error code: %d%n", error.getErrorCode());
        } finally {
            console.readLine("Press Enter to close.");
        }
    }

    static void createInitialAdmin(Connection connection, String username, char[] password) throws SQLException {
        createInitialAdmin(connection, username, password, false);
    }

    public static void createInitialAdmin(Connection connection, String username, char[] password, boolean betaDefault) throws SQLException {
        username = username.strip();
        if (username.isEmpty() || username.length() > 50) {
            throw new IllegalArgumentException("Enter a username of 1 to 50 characters.");
        }
        String value = new String(password);
        if ((!betaDefault && password.length < 12) || value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Use at least 12 characters and at most 72 UTF-8 bytes.");
        }

        connection.setAutoCommit(false);
        try (var lock = connection.prepareStatement("SELECT id FROM roles WHERE name='ADMIN' FOR UPDATE")) {
            int roleId;
            try (var result = lock.executeQuery()) {
                if (!result.next()) throw new SQLException("The ADMIN role has not been initialized.");
                roleId = result.getInt(1);
            }
            try (var check = connection.prepareStatement("SELECT user_id FROM user_roles WHERE role_id=? LIMIT 1")) {
                check.setInt(1, roleId);
                try (var result = check.executeQuery()) {
                    if (result.next()) throw new IllegalArgumentException("This database already has an administrator.");
                }
            }
            String salt = PasswordUtil.generateSalt();
            String hash = PasswordUtil.hash(value, salt);
            try (var user = connection.prepareStatement(
                    "INSERT INTO users (username, password_hash, salt, active) VALUES (?, ?, ?, TRUE)",
                    java.sql.Statement.RETURN_GENERATED_KEYS);
                 var role = connection.prepareStatement("INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)")) {
                user.setString(1, username);
                user.setString(2, hash);
                user.setString(3, salt);
                user.executeUpdate();
                int userId;
                try (var key = user.getGeneratedKeys()) {
                    if (!key.next()) throw new SQLException("The new user ID was not returned.");
                    userId = key.getInt(1);
                    role.setInt(1, userId);
                }
                role.setInt(2, roleId);
                role.executeUpdate();
                if (betaDefault) {
                    try (var finance = connection.prepareStatement(
                            "INSERT INTO user_roles (user_id, role_id) SELECT ?, id FROM roles WHERE name='FINANCIER'")) {
                        finance.setInt(1, userId);
                        finance.executeUpdate();
                    }
                }
            }
            connection.commit();
        } catch (SQLException | RuntimeException error) {
            connection.rollback();
            throw error;
        } finally {
            connection.setAutoCommit(true);
        }
    }
}