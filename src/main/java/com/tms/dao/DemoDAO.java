package com.tms.dao;

import com.tms.config.Database;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.List;

public final class DemoDAO {
    public enum Action { GENERATE, DELETE, REGENERATE, DECLINE }
    private static final List<String> REMOVAL_ORDER = List.of("audit_log", "expenses", "payments",
            "missions", "requests", "client_periods", "drivers", "vehicles", "clients");

    public boolean claimWelcome() throws SQLException {
        return RecordMutation.execute(Database.getConnection(),
                "UPDATE demo_settings SET welcome_seen=TRUE WHERE id=1 AND welcome_seen=FALSE") == 1;
    }

    public void apply(Action action, int actor) throws SQLException {
        try (Connection connection = Database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean generated;
                try (var statement = connection.createStatement();
                     var state = statement.executeQuery("SELECT has_demo FROM demo_settings WHERE id=1 FOR UPDATE")) {
                    if (!state.next()) throw new SQLException("Demo settings missing.");
                    generated = state.getBoolean(1);
                }
                if (generated && (action == Action.DELETE || action == Action.REGENERATE)) clear(connection);
                if ((action == Action.GENERATE && !generated) || action == Action.REGENERATE) seed(connection, actor);
                RecordMutation.execute(connection, """
                        UPDATE demo_settings SET welcome_seen=TRUE, has_demo=? WHERE id=1
                        """, action == Action.REGENERATE || action == Action.GENERATE || (generated && action == Action.DECLINE));
                connection.commit();
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                if (error instanceof SQLException sql && sql.getErrorCode() == 1451) {
                    throw new SQLException("Des données réelles sont liées à la démonstration. Aucune donnée n’a été supprimée.", error);
                }
                throw error;
            }
        }
    }

    private void clear(Connection connection) throws SQLException {
        for (String table : REMOVAL_ORDER) {
            // Table identifiers come exclusively from the static list above.
            RecordMutation.execute(connection, "DELETE t FROM " + table
                    + " t JOIN demo_records d ON d.record_id=t.id WHERE d.entity=?", table);
        }
        RecordMutation.execute(connection, "DELETE FROM demo_records");
    }

    private void seed(Connection connection, int actor) throws SQLException {
        int[] clients = new int[50], vehicles = new int[50], drivers = new int[50], requests = new int[50];
        String[] cities = {"Casablanca", "Tanger", "Agadir", "Fès", "Rabat", "Marrakech", "Oujda", "Kénitra"};
        String[] companies = {"Atlas Distribution", "Rif Emballages", "Souss Agrumes", "Gharb Équipements", "Tensift Textile"};
        String[] names = {"Salma Amrani", "Amine Tazi", "Nadia Filali", "Youssef Alaoui", "Imane Ziani"};
        String[] types = {"Fourgon", "Camion porteur", "Camion frigorifique", "Semi-remorque"};
        String[] cargo = {"Palettes de dattes", "Caisses d’agrumes", "Cartons de textile", "Pièces automobiles", "Matériel scolaire"};
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);

        for (int i = 0; i < 50; i++) {
            String number = String.format("%02d", i + 1);
            String city = cities[i % cities.length];
            LocalDateTime created = now.minusMonths(16).plusDays(i);
            boolean inactive = i >= 46;
            LocalDateTime requestDate = now.minusDays(12 + (i * 13L % 300));
            clients[i] = add(connection, "clients", "name,phone,email,address,tax_id,archived,created_at",
                    "[DÉMO] " + companies[i % companies.length] + " " + number, "+212 000 00 00 " + number,
                    "client" + number + "@tms-demo.example", "Zone logistique fictive " + number + ", " + city,
                    "DEMO-IF-" + number, inactive, created);
            boolean returning = i < 10;
            add(connection, "client_periods", "client_id,started_at,ended_at", clients[i], created,
                    inactive ? requestDate.plusDays(2) : returning ? created.plusMonths(3) : null);
            if (returning) add(connection, "client_periods", "client_id,started_at,ended_at", clients[i],
                    now.minusMonths(12), null);
            vehicles[i] = add(connection, "vehicles", "plate,type,capacity_kg,capacity_m3,model,vehicle_condition,purchase_condition,purchase_date",
                    "DEMO-MA-" + number, types[i % 4], 1800 + 1100 * (i % 4), 15 + 10 * (i % 4),
                    "Série logistique " + (i % 4 + 1), i % 7 == 0 ? "À réviser" : i % 3 == 0 ? "Excellent état" : "Bon état",
                    i % 3 == 0 ? "NEW" : "USED", now.minusMonths(12 + i).toLocalDate());
            drivers[i] = add(connection, "drivers", "full_name,phone,license_number,license_valid_until,vehicle_id",
                    "[DÉMO] " + names[i % names.length] + " " + number, "+212 000 00 01 " + number, "DEMO-P-" + number,
                    now.plusDays(330 + i).toLocalDate(), i % 5 == 0 ? null : vehicles[i]);
            String state = i < 18 ? "CLOSED" : i < 40 ? "VALIDATED" : i < 46 ? "DRAFT" : "CANCELLED";
            requests[i] = add(connection, "requests", "type,client_id,state,load_description,quantity,weight_per_item,created_at",
                    i % 2 == 0 ? "TRANSPORT_ONLY" : "SALE_WITH_DELIVERY", clients[i], state,
                    "[DÉMO] " + cargo[i % cargo.length] + " vers " + cities[(i + 2) % cities.length],
                    12 + i % 18, 15 + 5 * (i % 6), requestDate);
        }

        String[] current = {"TO_PLAN", "PLANNED", "IN_PROGRESS", "ARRIVED", "WAITING", "UNLOADING", "CANCELLED"};
        for (int i = 0; i < 50; i++) {
            int requestIndex = i < 18 ? i : 18 + (i - 18) % 22;
            String state = i < 18 ? "DONE" : current[(i - 18) % current.length];
            LocalDateTime start = i < 18 ? now.minusDays(4 + (i * 13L % 300))
                    : "PLANNED".equals(state) ? now.plusDays(1 + i % 9) : now.minusHours(3);
            boolean unassigned = "TO_PLAN".equals(state);
            boolean arrived = List.of("ARRIVED", "WAITING", "UNLOADING", "DONE").contains(state);
            boolean unloaded = List.of("UNLOADING", "DONE").contains(state);
            int mission = add(connection, "missions",
                    "request_id,vehicle_id,driver_id,state,planned_start,planned_end,actual_arrival,actual_start,actual_end",
                    requests[requestIndex], unassigned ? null : vehicles[i], unassigned ? null : drivers[i], state,
                    unassigned ? null : start, unassigned ? null : start.plusHours(6),
                    arrived ? start.plusHours(1) : null, unloaded ? start.plusHours(2) : null,
                    "DONE".equals(state) ? start.plusHours(3) : null);
            String payment = i < 18 ? "CONFIRMED" : List.of("ANNOUNCED","PENDING","REJECTED","CANCELLED").get(i % 4);
            add(connection, "payments", "request_id,amount,state,created_at",
                    requests[requestIndex], 650 + 137 * i, payment,
                    i < 18 ? start.plusDays(1) : now.minusDays(i % 8));
            if (i < 18 || arrived || "IN_PROGRESS".equals(state)) {
                add(connection, "expenses", "mission_id,category,amount,expense_date,reference",
                        mission, "Carburant", 230 + 9 * i, start.toLocalDate(), "DEMO-FUEL-" + (i + 1));
                if (i < 18) add(connection, "expenses", "mission_id,category,amount,expense_date,reference",
                        mission, "Péage", 45 + 2 * i, start.toLocalDate(), "DEMO-TOLL-" + (i + 1));
            }
            add(connection, "audit_log", "user_id,action,entity_type,entity_id,new_value,created_at",
                    actor, "CREATE_MISSION", "Mission", mission, "State: " + state,
                    unassigned || start.isAfter(now) ? now : start);
        }
    }

    private int add(Connection connection, String table, String columns, Object... values) throws SQLException {
        String placeholders = String.join(",", java.util.Collections.nCopies(values.length, "?"));
        try (var insert = connection.prepareStatement("INSERT INTO " + table + " (" + columns + ") VALUES (" + placeholders + ")",
                Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.length; i++) insert.setObject(i + 1, values[i]);
            insert.executeUpdate();
            try (var keys = insert.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Missing generated ID for " + table);
                int id = keys.getInt(1);
                RecordMutation.execute(connection, "INSERT INTO demo_records (entity,record_id) VALUES (?,?)", table, id);
                return id;
            }
        }
    }
}