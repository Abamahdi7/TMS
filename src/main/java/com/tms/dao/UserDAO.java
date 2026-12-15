package com.tms.dao;

import com.tms.config.Database;
import com.tms.model.Role;
import com.tms.model.User;

import java.sql.*;
import java.util.Optional;

public class UserDAO {

    /** Returns the user (with roles loaded) or empty if not found. */
    public Optional<User> findByUsername(String username) throws SQLException {
        Connection c = Database.getConnection();
        String sql = "SELECT id, username, password_hash, salt, active FROM users WHERE username = ?";

        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                User u = new User();
                u.setId(rs.getInt("id"));
                u.setUsername(rs.getString("username"));
                u.setPasswordHash(rs.getString("password_hash"));
                u.setSalt(rs.getString("salt"));
                u.setActive(rs.getBoolean("active"));
                loadRoles(u);
                return Optional.of(u);
            }
        }
    }

    public User.Profile findProfile(int userId) throws SQLException {
        String sql = """
                SELECT p.first_name, p.last_name, p.birth_date, p.national_id, p.email, p.phone
                FROM users u LEFT JOIN user_profiles p ON p.user_id = u.id
                WHERE u.id=? AND u.active=TRUE
                """;
        try (var statement = Database.getConnection().prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (var row = statement.executeQuery()) {
                if (!row.next()) throw new SecurityException("Ce compte est indisponible.");
                return new User.Profile(row.getString(1), row.getString(2),
                        row.getObject(3, java.time.LocalDate.class), row.getString(4),
                        row.getString(5), row.getString(6));
            }
        }
    }

    public void saveProfile(int userId, User.Profile profile) throws SQLException {
        String sql = """
                INSERT INTO user_profiles (user_id, first_name, last_name, birth_date, national_id, email, phone)
                SELECT id, changes.profile_first, changes.profile_last, changes.profile_birth,
                    changes.profile_cin, changes.profile_email, changes.profile_phone
                FROM users JOIN (SELECT ? profile_first, ? profile_last, ? profile_birth, ? profile_cin,
                                        ? profile_email, ? profile_phone) changes
                WHERE id=? AND active=TRUE
                ON DUPLICATE KEY UPDATE first_name=profile_first, last_name=profile_last, birth_date=profile_birth,
                    national_id=profile_cin, email=profile_email, phone=profile_phone
                """;
        try (var statement = Database.getConnection().prepareStatement(sql)) {
            statement.setString(1, profile.firstName());
            statement.setString(2, profile.lastName());
            statement.setObject(3, profile.birthDate());
            statement.setString(4, profile.nationalId());
            statement.setString(5, profile.email());
            statement.setString(6, profile.phone());
            statement.setInt(7, userId);
            statement.executeUpdate();
        }
    }

    private void loadRoles(User user) throws SQLException {
        Connection c = Database.getConnection();
        String sql = "SELECT r.name FROM roles r " +
                "JOIN user_roles ur ON ur.role_id = r.id " +
                "WHERE ur.user_id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, user.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    user.getRoles().add(Role.valueOf(rs.getString("name")));
                }
            }
        }
    }
}