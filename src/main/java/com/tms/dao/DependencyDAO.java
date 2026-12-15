package com.tms.dao;

import com.tms.config.Database;
import com.tms.model.Role;
import com.tms.util.Session;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class DependencyDAO {
    // Child-to-parent order. ASSIGNMENT is a nullable link, never a driver deletion.
    public enum Entity {
        EXPENSE("expenses", "Dépense"), PAYMENT("payments", "Paiement"), MISSION("missions", "Mission"),
        REQUEST("requests", "Demande"), PERIOD("client_periods", "Période de relation"),
        ASSIGNMENT("drivers", "Affectation chauffeur"), DRIVER("drivers", "Chauffeur"),
        VEHICLE("vehicles", "Véhicule"), CLIENT("clients", "Client");

        final String table;
        private final String label;
        Entity(String table, String label) { this.table = table; this.label = label; }
        public String label() { return label; }
    }

    public record Link(Entity entity, int id, boolean historical) {}
    public record Plan(Entity entity, int id, boolean historical, List<Link> links) {
        public boolean highImpact() {
            return historical || links.size() >= 10 || links.stream().anyMatch(Link::historical);
        }
        public boolean hasConsequences() { return highImpact() || !links.isEmpty(); }
    }

    public Plan inspect(Entity entity, int id) throws SQLException {
        Session.requireRole(Role.ADMIN);
        verifyRoot(entity);
        try (Connection connection = Database.openConnection()) {
            return inspect(connection, entity, id, false);
        }
    }

    private Plan inspect(Connection connection, Entity entity, int id, boolean lock) throws SQLException {
        List<Link> references = new ArrayList<>();
        Link root = scan(connection, entity, "id", id, lock).stream().findFirst()
                .orElseThrow(() -> new SQLException("Cet enregistrement n’existe plus."));
        collect(connection, entity, id, lock, references);
        references.sort(Comparator.comparing(Link::entity).thenComparingInt(Link::id));
        return new Plan(entity, id, root.historical(), List.copyOf(references));
    }

    private void collect(Connection connection, Entity parent, int id, boolean lock, List<Link> result) throws SQLException {
        switch (parent) {
            case CLIENT -> {
                children(connection, Entity.PERIOD, "client_id", id, lock, result);
                children(connection, Entity.REQUEST, "client_id", id, lock, result);
            }
            case VEHICLE -> {
                children(connection, Entity.ASSIGNMENT, "vehicle_id", id, lock, result);
                children(connection, Entity.MISSION, "vehicle_id", id, lock, result);
            }
            case DRIVER -> children(connection, Entity.MISSION, "driver_id", id, lock, result);
            case REQUEST -> {
                children(connection, Entity.MISSION, "request_id", id, lock, result);
                children(connection, Entity.PAYMENT, "request_id", id, lock, result);
            }
            case MISSION -> children(connection, Entity.EXPENSE, "mission_id", id, lock, result);
            default -> { }
        }
    }

    private void children(Connection connection, Entity type, String key, int id, boolean lock, List<Link> result) throws SQLException {
        for (Link link : scan(connection, type, key, id, lock)) {
            result.add(link);
            collect(connection, type, link.id(), lock, result);
        }
    }

    private List<Link> scan(Connection connection, Entity type, String key, int id, boolean lock) throws SQLException {
        String historical = switch (type) {
            case PAYMENT, EXPENSE -> "TRUE";
            case MISSION -> "state NOT IN ('PLANNED','TO_PLAN')";
            case REQUEST -> "state='CLOSED'";
            case PERIOD -> "ended_at IS NOT NULL";
            default -> "FALSE";
        };
        // All identifiers are internal constants. Parameter values never become SQL text.
        String sql = "SELECT id," + historical + " FROM " + type.table + " WHERE " + key + "=? ORDER BY id"
                + (lock ? " FOR UPDATE" : "");
        List<Link> links = new ArrayList<>();
        try (var query = connection.prepareStatement(sql)) {
            query.setInt(1, id);
            try (var rows = query.executeQuery()) {
                while (rows.next()) links.add(new Link(type, rows.getInt(1), rows.getBoolean(2)));
            }
        }
        return links;
    }

    public void delete(Plan expected, boolean confirmedHighImpact) throws SQLException {
        Session.requireRole(Role.ADMIN);
        verifyRoot(expected.entity());
        if (expected.highImpact() && !confirmedHighImpact) throw new SQLException("Une seconde confirmation est obligatoire.");
        int actor = Session.getUser().getId();
        try (Connection connection = Database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                if (!expected.equals(inspect(connection, expected.entity(), expected.id(), true))) {
                    throw new SQLException("Les liens ont changé. Vérifiez de nouveau la liste.");
                }
                for (Link link : expected.links()) {
                    if (link.entity() == Entity.ASSIGNMENT) {
                        RecordMutation.execute(connection, "UPDATE drivers SET vehicle_id=NULL WHERE id=? AND vehicle_id=?",
                                link.id(), expected.id());
                    } else {
                        remove(connection, link.entity(), link.id());
                    }
                }
                remove(connection, expected.entity(), expected.id());
                RecordMutation.execute(connection, """
                        INSERT INTO audit_log (user_id,action,entity_type,entity_id,new_value)
                        VALUES (?,'PERMANENT_DELETE',?,?,?)
                        """, actor, expected.entity().name(), expected.id(),
                        Integer.toString(expected.links().size() + 1));
                connection.commit();
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    private void verifyRoot(Entity entity) {
        if (entity == Entity.ASSIGNMENT || entity == Entity.PERIOD) {
            throw new IllegalArgumentException("Sélectionnez la fiche principale.");
        }
    }

    private void remove(Connection connection, Entity entity, int id) throws SQLException {
        if (RecordMutation.execute(connection, "DELETE FROM " + entity.table + " WHERE id=?", id) != 1) {
            throw new SQLException("Les liens ont changé. Vérifiez de nouveau la liste.");
        }
        RecordMutation.execute(connection, "DELETE FROM demo_records WHERE entity=? AND record_id=?", entity.table, id);
    }
}