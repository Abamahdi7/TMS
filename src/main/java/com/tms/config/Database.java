package com.tms.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class Database {
    private static Connection connection;

    private Database() {}

    public static Connection openConnection() throws SQLException {
        Properties configuration = new Properties();
        String location = System.getenv("TMS_DB_CONFIG");
        String appData = System.getenv("LOCALAPPDATA");
        Path defaultConfig = appData == null ? Path.of(System.getProperty("user.home"), ".tms", "database.properties")
                : Path.of(appData, "TMS", "database.properties");
        Path file = location == null || location.isBlank() ? defaultConfig : Path.of(location);
        if (Files.exists(file) || (location != null && !location.isBlank())) {
            try (var input = Files.newBufferedReader(file)) {
                configuration.load(input);
            } catch (IOException e) {
                throw new SQLException("Impossible de lire la configuration MySQL.", e);
            }
        }
        return DriverManager.getConnection(
                System.getenv().getOrDefault("TMS_DB_URL", configuration.getProperty("url", "jdbc:mysql://127.0.0.1:3306/tms?serverTimezone=UTC")),
                System.getenv().getOrDefault("TMS_DB_USER", configuration.getProperty("user", "tms_app")),
                System.getenv().getOrDefault("TMS_DB_PASSWORD", configuration.getProperty("password", "")));
    }

    public static synchronized Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed() || !connection.isValid(2)) {
            close();
            connection = openConnection();
        }
        return connection;
    }

    public static synchronized void close() {
        try {
            if (connection != null) connection.close();
        } catch (SQLException ignored) {
            // A failed connection can be discarded.
        } finally {
            connection = null;
        }
    }
}