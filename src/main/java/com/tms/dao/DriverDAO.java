package com.tms.dao;

import com.tms.config.Database;
import com.tms.model.Driver;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DriverDAO {

    public void insert(Driver d) throws SQLException {
        String sql = "INSERT INTO drivers (full_name, phone, license_number, license_valid_until) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = Database.getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, d.getFullName());
            ps.setString(2, d.getPhone());
            ps.setString(3, d.getLicenseNumber());
            ps.setDate(4, d.getLicenseValidUntil() != null ? Date.valueOf(d.getLicenseValidUntil()) : null);
            ps.executeUpdate();
            try (var key = ps.getGeneratedKeys()) {
                if (key.next()) d.setId(key.getInt(1));
            }
        }
    }

    public void update(Driver d) throws SQLException {
        RecordMutation.change("UPDATE drivers SET full_name=?, phone=?, license_number=?, license_valid_until=? WHERE id=? AND archived=FALSE",
                "Ce chauffeur n’est plus disponible.", d.getFullName(), d.getPhone(), d.getLicenseNumber(),
                d.getLicenseValidUntil(), d.getId());
    }

    public void delete(int id) throws SQLException {
        RecordMutation.delete("DELETE FROM drivers WHERE id=?", id, "Ce chauffeur n’existe plus.",
                "Ce chauffeur est lié à une mission et ne peut pas être supprimé.");
    }

    public void assignVehicle(int driverId, Integer vehicleId) throws SQLException {
        String sql = """
                UPDATE drivers d SET d.vehicle_id=?
                WHERE d.id=? AND d.archived=FALSE
                AND (? IS NULL OR EXISTS (SELECT 1 FROM vehicles v WHERE v.id=? AND v.archived=FALSE))
                """;
        try (PreparedStatement statement = Database.getConnection().prepareStatement(sql)) {
            statement.setObject(1, vehicleId);
            statement.setInt(2, driverId);
            statement.setObject(3, vehicleId);
            statement.setObject(4, vehicleId);
            if (statement.executeUpdate() != 1) throw new SQLException("Chauffeur ou véhicule indisponible.");
        }
    }

    public List<Driver> findAllActive() throws SQLException {
        List<Driver> list = new ArrayList<>();
        String sql = "SELECT d.*, v.plate FROM drivers d LEFT JOIN vehicles v ON d.vehicle_id=v.id WHERE d.archived=FALSE ORDER BY d.full_name";
        try (Statement st = Database.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Driver d = new Driver();
                d.setId(rs.getInt("id"));
                d.setFullName(rs.getString("full_name"));
                d.setPhone(rs.getString("phone"));
                d.setLicenseNumber(rs.getString("license_number"));
                Date date = rs.getDate("license_valid_until");
                if (date != null) d.setLicenseValidUntil(date.toLocalDate());
                d.setVehicleId(rs.getObject("vehicle_id", Integer.class));
                d.setVehiclePlate(rs.getString("plate"));
                list.add(d);
            }
        }
        return list;
    }
}