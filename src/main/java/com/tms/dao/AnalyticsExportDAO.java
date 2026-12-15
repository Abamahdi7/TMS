package com.tms.dao;

import com.tms.config.Database;
import com.tms.util.Session;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class AnalyticsExportDAO {
    public record Period(LocalDate from, LocalDate through) {
        public Period {
            if (from == null || through == null || through.isBefore(from) || through.getYear() >= 9999
                    || from.getYear() < 1900 || java.time.temporal.ChronoUnit.MONTHS.between(from.withDayOfMonth(1),
                    through.withDayOfMonth(1)) >= 120) {
                throw new IllegalArgumentException("Sélectionnez une période valide de 120 mois au maximum.");
            }
        }
    }
    public record Entry(String kind, int id, Integer request, Integer mission, LocalDateTime date,
                        String client, String description, String status, BigDecimal amount,
                        Integer quantity, BigDecimal weight) {}
    public record Dataset(Period period, List<Entry> entries) {}

    public Dataset load(Period period) throws SQLException {
        Session.requireAuthenticated();
        var rows = new ArrayList<Entry>();
        try (Connection connection = Database.openConnection()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setReadOnly(true);
            connection.setAutoCommit(false);
            read(connection, period, rows, "REQUEST", """
                    SELECT r.id, r.id request_id, NULL mission_id, r.created_at occurred_at, c.name client,
                           r.load_description description, r.state status, NULL amount, r.quantity quantity,
                           r.quantity*r.weight_per_item weight
                    FROM requests r JOIN clients c ON c.id=r.client_id
                    WHERE r.created_at>=? AND r.created_at<? ORDER BY r.created_at,r.id
                    """);
            read(connection, period, rows, "MISSION", """
                    SELECT m.id,m.request_id,m.id mission_id,COALESCE(m.planned_start,r.created_at) occurred_at,
                           c.name client, CONCAT_WS(' · ',v.plate,d.full_name) description,m.state status,
                           NULL amount,NULL quantity,NULL weight
                    FROM missions m JOIN requests r ON r.id=m.request_id JOIN clients c ON c.id=r.client_id
                    LEFT JOIN vehicles v ON v.id=m.vehicle_id LEFT JOIN drivers d ON d.id=m.driver_id
                    WHERE COALESCE(m.planned_start,r.created_at)>=? AND COALESCE(m.planned_start,r.created_at)<?
                    ORDER BY occurred_at,m.id
                    """);
            read(connection, period, rows, "PAYMENT", """
                    SELECT p.id,p.request_id,NULL mission_id,p.created_at occurred_at,c.name client,
                           NULL description,p.state status,p.amount,NULL quantity,NULL weight
                    FROM payments p JOIN requests r ON r.id=p.request_id JOIN clients c ON c.id=r.client_id
                    WHERE p.created_at>=? AND p.created_at<? ORDER BY p.created_at,p.id
                    """);
            read(connection, period, rows, "EXPENSE", """
                    SELECT e.id,m.request_id,e.mission_id,CAST(e.expense_date AS DATETIME) occurred_at,c.name client,
                           CONCAT_WS(' · ',e.category,NULLIF(e.reference,'')) description,NULL status,e.amount,
                           NULL quantity,NULL weight
                    FROM expenses e JOIN missions m ON m.id=e.mission_id JOIN requests r ON r.id=m.request_id
                    JOIN clients c ON c.id=r.client_id
                    WHERE e.expense_date>=? AND e.expense_date<? ORDER BY e.expense_date,e.id
                    """);
        }
        return new Dataset(period, List.copyOf(rows));
    }

    private void read(Connection connection, Period period, List<Entry> rows, String kind, String sql) throws SQLException {
        try (var query = connection.prepareStatement(sql)) {
            query.setObject(1, period.from().atStartOfDay());
            query.setObject(2, period.through().plusDays(1).atStartOfDay());
            try (ResultSet result = query.executeQuery()) {
                while (result.next()) {
                    rows.add(new Entry(kind,result.getInt("id"),result.getObject("request_id",Integer.class),
                            result.getObject("mission_id",Integer.class),result.getObject("occurred_at",LocalDateTime.class),
                            result.getString("client"),result.getString("description"),result.getString("status"),
                            result.getBigDecimal("amount"),result.getObject("quantity",Integer.class),result.getBigDecimal("weight")));
                }
            }
        }
    }
}