package com.tms.dao;

import com.tms.config.Database;

import java.sql.Connection;
import java.sql.SQLException;

final class RecordMutation {
    private RecordMutation() {}

    static int execute(Connection connection, String sql, Object... parameters) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                statement.setObject(index + 1, parameters[index]);
            }
            return statement.executeUpdate();
        }
    }

    static void change(String sql, String unavailable, Object... parameters) throws SQLException {
        if (execute(Database.getConnection(), sql, parameters) != 1) throw new SQLException(unavailable);
    }

    static void delete(String sql, int id, String unavailable, String dependencies) throws SQLException {
        try {
            change(sql, unavailable, id);
        } catch (SQLException e) {
            throw blocked(e, dependencies);
        }
    }

    static SQLException blocked(SQLException error, String message) {
        return error.getErrorCode() == 1451 ? new SQLException(message, error) : error;
    }
}