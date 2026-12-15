package com.tms.dao;

import com.tms.config.Database;
import com.tms.model.Vehicle;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class VehicleDAO {

    public void insert(Vehicle v) throws SQLException {
        String sql = "INSERT INTO vehicles (plate, type, capacity_kg, capacity_m3, model, vehicle_condition, purchase_condition, purchase_date) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = Database.getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, v.getPlate());
            ps.setString(2, v.getType());
            ps.setBigDecimal(3, v.getCapacityKg());
            ps.setBigDecimal(4, v.getCapacityM3());
            ps.setString(5, v.getModel());
            ps.setString(6, v.getVehicleCondition());
            ps.setString(7, v.getPurchaseCondition());
            ps.setObject(8, v.getPurchaseDate());
            ps.executeUpdate();
            try (var key = ps.getGeneratedKeys()) {
                if (key.next()) v.setId(key.getInt(1));
            }
        }
    }

    public List<Vehicle> findAllActive() throws SQLException {
        List<Vehicle> list = new ArrayList<>();
        String sql = "SELECT * FROM vehicles WHERE archived = FALSE ORDER BY plate";
        try (Statement st = Database.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Vehicle v = new Vehicle();
                v.setId(rs.getInt("id"));
                v.setPlate(rs.getString("plate"));
                v.setType(rs.getString("type"));
                v.setCapacityKg(rs.getBigDecimal("capacity_kg"));
                v.setCapacityM3(rs.getBigDecimal("capacity_m3"));
                v.setModel(rs.getString("model"));
                v.setVehicleCondition(rs.getString("vehicle_condition"));
                v.setPurchaseCondition(rs.getString("purchase_condition"));
                v.setPurchaseDate(rs.getObject("purchase_date", java.time.LocalDate.class));
                list.add(v);
            }
        }
        return list;
    }

    public void update(Vehicle v) throws SQLException {
        RecordMutation.change("""
                UPDATE vehicles SET plate=?, type=?, capacity_kg=?, model=?, vehicle_condition=?,
                    purchase_condition=?, purchase_date=? WHERE id=? AND archived=FALSE
                """, "Ce véhicule n’est plus disponible.", v.getPlate(), v.getType(), v.getCapacityKg(),
                v.getModel(), v.getVehicleCondition(), v.getPurchaseCondition(), v.getPurchaseDate(), v.getId());
    }

    public void delete(int id) throws SQLException {
        RecordMutation.delete("DELETE FROM vehicles WHERE id=?", id, "Ce véhicule n’existe plus.",
                "Ce véhicule est lié à une mission ou à un chauffeur. La suppression est bloquée.");
    }

    public boolean existsPlate(String plate, int exceptId) throws SQLException {
        String sql = "SELECT 1 FROM vehicles WHERE plate = ? AND id<>?";
        try (PreparedStatement ps = Database.getConnection().prepareStatement(sql)) {
            ps.setString(1, plate);
            ps.setInt(2, exceptId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }
}