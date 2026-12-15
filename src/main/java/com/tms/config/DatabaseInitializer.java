package com.tms.config;

import com.tms.util.SeedAdmin;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;

public final class DatabaseInitializer {
    private DatabaseInitializer() {}

    public static void initialize() throws Exception {
        try (Connection connection = Database.openConnection(); var statement = connection.createStatement()) {
            try (var result = statement.executeQuery("SELECT GET_LOCK(CONCAT('tms:init:', MD5(DATABASE())), 15)")) {
                if (!result.next() || result.getInt(1) != 1) throw new SQLException("Database initialization is busy.");
            }
            if (!exists(connection, "users", null) || !exists(connection, "audit_log", null)) run(connection, "schema.sql");
            if (!exists(connection, "client_periods", null) || !exists(connection, "vehicles", "model") || !exists(connection, "drivers", "vehicle_id")) {
                run(connection, "001-client-periods-and-fleet.sql");
            }
            if (!exists(connection, "user_profiles", null)) run(connection, "002-user-profiles.sql");
            if (!exists(connection, "demo_settings", null) || !exists(connection, "demo_records", null)) {
                run(connection, "003-demo-management.sql");
            }
            boolean empty;
            try (var users = statement.executeQuery("SELECT COUNT(*) FROM users")) {
                users.next();
                empty = users.getLong(1) == 0;
            }
            if (empty) SeedAdmin.createInitialAdmin(connection, "admin", "admin123".toCharArray(), true);
        }
    }

    private static boolean exists(Connection connection, String table, String column) throws SQLException {
        var metadata = connection.getMetaData();
        try (var rows = column == null ? metadata.getTables(connection.getCatalog(), null, table, new String[]{"TABLE"})
                : metadata.getColumns(connection.getCatalog(), null, table, column)) {
            while (rows.next()) {
                if (table.equalsIgnoreCase(rows.getString("TABLE_NAME"))
                        && (column == null || column.equalsIgnoreCase(rows.getString("COLUMN_NAME")))) return true;
            }
            return false;
        }
    }

    private static void run(Connection connection, String name) throws Exception {
        String sql;
        try (var stream = DatabaseInitializer.class.getResourceAsStream("/db/" + name)) {
            if (stream == null) throw new SQLException("Missing database script: " + name);
            sql = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (var statement = connection.createStatement()) {
            for (String command : sql.replaceAll("(?m)^\\s*--.*$", "").split(";")) {
                String step = command.strip();
                if (step.startsWith("ALTER TABLE vehicles") && exists(connection, "vehicles", "model")) continue;
                if (step.startsWith("ALTER TABLE drivers") && exists(connection, "drivers", "vehicle_id")) continue;
                if (!step.isEmpty()) statement.execute(step);
            }
        }
    }
}