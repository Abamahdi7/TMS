package com.tms.dao;

import com.tms.config.Database;
import com.tms.model.*;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MissionDAO {

    public void insert(Mission m) throws SQLException {
        save(m, false);
    }

    public void updatePlan(Mission m) throws SQLException {
        save(m, true);
    }

    public void delete(int id) throws SQLException {
        RecordMutation.delete("DELETE FROM missions WHERE id=? AND state IN ('PLANNED','TO_PLAN')", id,
                "Seule une mission non démarrée peut être supprimée.",
                "Cette mission est liée à des dépenses et ne peut pas être supprimée.");
    }

    private void save(Mission m, boolean editing) throws SQLException {
        String sql = "INSERT INTO missions (request_id, vehicle_id, driver_id, state, planned_start, planned_end) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection connection = Database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                lockResource(connection, "SELECT id FROM requests WHERE id=? AND state='VALIDATED' FOR UPDATE",
                        m.getRequest().getId(), "La demande n’est plus validée.");
                lockResource(connection, "SELECT id FROM vehicles WHERE id=? AND archived=FALSE FOR UPDATE",
                        m.getVehicle().getId(), "Le véhicule n’est plus disponible.");
                lockResource(connection, "SELECT id FROM drivers WHERE id=? AND archived=FALSE FOR UPDATE",
                        m.getDriver().getId(), "Le chauffeur n’est plus disponible.");
                if (hasConflict(connection, m.getVehicle().getId(), m.getDriver().getId(),
                        Timestamp.valueOf(m.getPlannedStart()), Timestamp.valueOf(m.getPlannedEnd()), editing ? m.getId() : 0)) {
                    throw new SQLException("Le véhicule ou le chauffeur est déjà occupé sur ce créneau.");
                }
                if (editing) {
                    int changed = RecordMutation.execute(connection, """
                            UPDATE missions SET request_id=?, vehicle_id=?, driver_id=?, planned_start=?, planned_end=?, state='PLANNED'
                            WHERE id=? AND state IN ('PLANNED','TO_PLAN')
                              AND NOT EXISTS (SELECT 1 FROM expenses e WHERE e.mission_id=missions.id)
                            """, m.getRequest().getId(), m.getVehicle().getId(), m.getDriver().getId(),
                            m.getPlannedStart(), m.getPlannedEnd(), m.getId());
                    if (changed != 1) throw new SQLException("Seule une mission non démarrée et sans dépenses peut être modifiée.");
                } else {
                    try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                        insertMission(ps, m);
                    }
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    private void lockResource(Connection connection, String sql, int id, String message) throws SQLException {
        try (PreparedStatement lock = connection.prepareStatement(sql)) {
            lock.setInt(1, id);
            try (ResultSet row = lock.executeQuery()) {
                if (!row.next()) throw new SQLException(message);
            }
        }
    }

    private void insertMission(PreparedStatement ps, Mission m) throws SQLException {
        ps.setInt(1, m.getRequest().getId());
        ps.setInt(2, m.getVehicle().getId());
        ps.setInt(3, m.getDriver().getId());
        ps.setString(4, m.getState().name());
        ps.setTimestamp(5, Timestamp.valueOf(m.getPlannedStart()));
        ps.setTimestamp(6, Timestamp.valueOf(m.getPlannedEnd()));
        ps.executeUpdate();
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (!keys.next()) throw new SQLException("Identifiant de la mission indisponible.");
            m.setId(keys.getInt(1));
        }
    }


    // Checks if a vehicle or driver is already booked during the requested time period.

    public boolean hasConflict(int vehicleId, int driverId, Timestamp start, Timestamp end) throws SQLException {
        return hasConflict(Database.getConnection(), vehicleId, driverId, start, end, 0);
    }

    private boolean hasConflict(Connection connection, int vehicleId, int driverId, Timestamp start, Timestamp end, int exceptId) throws SQLException {
        String sql = "SELECT 1 FROM missions " +
                "WHERE state NOT IN ('CANCELLED', 'DONE') " +
                "AND (vehicle_id = ? OR driver_id = ?) " +
                "AND planned_start < ? AND planned_end > ? AND id <> ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, vehicleId);
            ps.setInt(2, driverId);
            ps.setTimestamp(3, end);
            ps.setTimestamp(4, start);
            ps.setInt(5, exceptId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void updateProgress(int missionId, MissionState previous, MissionState next,
                               java.time.LocalDateTime arrival,
                               java.time.LocalDateTime start,
                               java.time.LocalDateTime end) throws SQLException {
        try (Connection connection = Database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                int requestId;
                try (var query = connection.prepareStatement("SELECT request_id FROM missions WHERE id=?")) {
                    query.setInt(1, missionId);
                    try (var result = query.executeQuery()) {
                        if (!result.next()) throw new SQLException("La mission n’existe plus.");
                        requestId = result.getInt(1);
                    }
                }
                lockResource(connection, "SELECT id FROM requests WHERE id=? FOR UPDATE", requestId, "La demande n’existe plus.");
                int changed = RecordMutation.execute(connection, """
                        UPDATE missions SET state=?, actual_arrival=?, actual_start=?, actual_end=?
                        WHERE id=? AND state=? AND request_id=?
                        """, next.name(), arrival, start, end, missionId, previous.name(), requestId);
                if (changed != 1) throw new SQLException("Le statut de la mission a changé. Actualisez la liste.");
                if (next == MissionState.DONE || next == MissionState.CANCELLED) {
                    RecordMutation.execute(connection, """
                            UPDATE requests r SET state='CLOSED' WHERE id=? AND state='VALIDATED'
                              AND NOT EXISTS (SELECT 1 FROM missions m WHERE m.request_id=r.id
                                              AND m.state NOT IN ('DONE','CANCELLED'))
                              AND EXISTS (SELECT 1 FROM missions completed WHERE completed.request_id=r.id AND completed.state='DONE')
                            """, requestId);
                }
                connection.commit();
            } catch (SQLException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    public List<Mission> findAll() throws SQLException {
        List<Mission> list = new ArrayList<>();
        String sql = "SELECT m.id, m.state, m.planned_start, m.planned_end, " +
                "m.actual_arrival, m.actual_start, m.actual_end, " + // ADDED ACTUAL TIMES HERE
                "r.id AS req_id, r.type AS req_type, " +
                "v.id AS v_id, v.plate AS v_plate, " +
                "d.id AS d_id, d.full_name AS d_name " +
                "FROM missions m " +
                "JOIN requests r ON m.request_id = r.id " +
                "LEFT JOIN vehicles v ON m.vehicle_id = v.id " +
                "LEFT JOIN drivers d ON m.driver_id = d.id " +
                "ORDER BY m.planned_start DESC";

        try (Statement st = Database.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Mission m = new Mission();
                m.setId(rs.getInt("id"));
                m.setState(MissionState.valueOf(rs.getString("state")));

                Timestamp start = rs.getTimestamp("planned_start");
                if (start != null) m.setPlannedStart(start.toLocalDateTime());
                Timestamp end = rs.getTimestamp("planned_end");
                if (end != null) m.setPlannedEnd(end.toLocalDateTime());

                // Fetch the new F8 Times
                Timestamp arr = rs.getTimestamp("actual_arrival");
                if (arr != null) m.setActualArrival(arr.toLocalDateTime());
                Timestamp stTime = rs.getTimestamp("actual_start");
                if (stTime != null) m.setActualStart(stTime.toLocalDateTime());
                Timestamp en = rs.getTimestamp("actual_end");
                if (en != null) m.setActualEnd(en.toLocalDateTime());

                Request req = new Request();
                req.setId(rs.getInt("req_id"));
                req.setType(RequestType.valueOf(rs.getString("req_type")));
                m.setRequest(req);

                Vehicle v = new Vehicle();
                v.setId(rs.getInt("v_id"));
                v.setPlate(rs.getString("v_plate"));
                m.setVehicle(v);

                // Fixed the ambiguous Driver reference here
                com.tms.model.Driver d = new com.tms.model.Driver();
                d.setId(rs.getInt("d_id"));
                d.setFullName(rs.getString("d_name"));
                m.setDriver(d);

                list.add(m);
            }
        }
        return list;
    }
}