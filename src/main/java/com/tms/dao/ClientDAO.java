package com.tms.dao;

import com.tms.config.Database;
import com.tms.model.Client;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ClientDAO {

    public void insert(Client c) throws SQLException {
        String sql = "INSERT INTO clients (name, phone, email, address, tax_id) VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = Database.openConnection();
             PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            connection.setAutoCommit(false);
            ps.setString(1, c.getName());
            ps.setString(2, c.getPhone());
            ps.setString(3, c.getEmail());
            ps.setString(4, c.getAddress());
            ps.setString(5, c.getTaxId());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Identifiant du client indisponible.");
                c.setId(keys.getInt(1));
            }
            openPeriod(connection, c.getId());
            connection.commit();
        }
    }

    public void setArchived(int id, boolean archived) throws SQLException {
        try (Connection connection = Database.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE clients SET archived=? WHERE id=? AND archived<>?")) {
                update.setBoolean(1, archived);
                update.setInt(2, id);
                update.setBoolean(3, archived);
                if (update.executeUpdate() != 1) {
                    throw new SQLException("Le statut du client a déjà changé.");
                }
                if (archived) {
                    try (PreparedStatement close = connection.prepareStatement(
                            "UPDATE client_periods SET ended_at=CURRENT_TIMESTAMP WHERE client_id=? AND ended_at IS NULL")) {
                        close.setInt(1, id);
                        close.executeUpdate();
                    }
                } else {
                    openPeriod(connection, id);
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    private void openPeriod(Connection connection, int id) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO client_periods (client_id, started_at) VALUES (?, CURRENT_TIMESTAMP)")) {
            insert.setInt(1, id);
            insert.executeUpdate();
        }
    }

    public void updateAddress(int id, String address) throws SQLException {
        try (PreparedStatement update = Database.getConnection().prepareStatement(
                "UPDATE clients SET address=? WHERE id=?")) {
            update.setString(1, address);
            update.setInt(2, id);
            update.executeUpdate();
        }
    }

    public void delete(int id) throws SQLException {
        try (Connection connection = Database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lock = connection.prepareStatement("SELECT id FROM clients WHERE id=? FOR UPDATE")) {
                    lock.setInt(1, id);
                    try (ResultSet rows = lock.executeQuery()) {
                        if (!rows.next()) throw new SQLException("Ce client n’existe plus.");
                    }
                }
                try (PreparedStatement history = connection.prepareStatement(
                        "SELECT id FROM client_periods WHERE client_id=? AND ended_at IS NOT NULL")) {
                    history.setInt(1, id);
                    try (ResultSet rows = history.executeQuery()) {
                        if (rows.next()) throw new SQLException("Ce client possède un historique de relation et ne peut pas être supprimé.");
                    }
                }
                RecordMutation.execute(connection, "DELETE FROM client_periods WHERE client_id=?", id);
                if (RecordMutation.execute(connection, "DELETE FROM clients WHERE id=?", id) != 1) {
                    throw new SQLException("Ce client n’existe plus.");
                }
                connection.commit();
            } catch (SQLException error) {
                connection.rollback();
                throw RecordMutation.blocked(error, "Ce client est lié à des demandes et ne peut pas être supprimé.");
            }
        }
    }

    public void update(Client c) throws SQLException {
        String sql = "UPDATE clients SET name=?, phone=?, email=?, address=?, tax_id=? WHERE id=?";
        try (PreparedStatement ps = Database.getConnection().prepareStatement(sql)) {
            ps.setString(1, c.getName());
            ps.setString(2, c.getPhone());
            ps.setString(3, c.getEmail());
            ps.setString(4, c.getAddress());
            ps.setString(5, c.getTaxId());
            ps.setInt(6, c.getId());
            if (ps.executeUpdate() != 1) throw new SQLException("Ce client n’existe plus.");
        }
    }

    public List<Client> findAllActive() throws SQLException {
        return findClients(false);
    }

    public List<Client> findClients(boolean includeArchived) throws SQLException {
        List<Client> list = new ArrayList<>();
        String sql = """
                SELECT c.*, CASE WHEN c.archived THEN
                    (SELECT MAX(p.ended_at) FROM client_periods p WHERE p.client_id=c.id)
                END AS ended_at
                FROM clients c
                """ + (includeArchived ? "" : " WHERE c.archived=FALSE") + " ORDER BY c.created_at DESC, c.id DESC";
        try (Statement st = Database.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    public boolean hasMatchingContact(Client client) throws SQLException {
        String sql = """
                SELECT 1 FROM clients WHERE name=? AND id<>?
                AND ((? <> '' AND email=?) OR (? <> '' AND REGEXP_REPLACE(phone, '[^0-9]', '')=?))
                LIMIT 1
                """;
        String email = client.getEmail() == null ? "" : client.getEmail();
        String phone = client.getPhone() == null ? "" : client.getPhone().replaceAll("[^0-9]", "");
        try (PreparedStatement match = Database.getConnection().prepareStatement(sql)) {
            match.setString(1, client.getName());
            match.setInt(2, client.getId());
            match.setString(3, email);
            match.setString(4, email);
            match.setString(5, phone);
            match.setString(6, phone);
            try (ResultSet result = match.executeQuery()) {
                return result.next();
            }
        }
    }

    public boolean hasDuplicateTaxId(String taxId, int exceptId) throws SQLException {
        if (taxId == null || taxId.isBlank()) return false;
        String sql = "SELECT 1 FROM clients WHERE tax_id = ? AND id<>?";
        try (PreparedStatement ps = Database.getConnection().prepareStatement(sql)) {
            ps.setString(1, taxId);
            ps.setInt(2, exceptId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private Client mapRow(ResultSet rs) throws SQLException {
        Client c = new Client();
        c.setId(rs.getInt("id"));
        c.setName(rs.getString("name"));
        c.setPhone(rs.getString("phone"));
        c.setEmail(rs.getString("email"));
        c.setAddress(rs.getString("address"));
        c.setTaxId(rs.getString("tax_id"));
        c.setArchived(rs.getBoolean("archived"));
        c.setCreatedAt(rs.getObject("created_at", java.time.LocalDateTime.class));
        c.setEndedAt(rs.getObject("ended_at", java.time.LocalDateTime.class));
        return c;
    }
}