package com.tms.dao;

import com.tms.config.Database;
import com.tms.model.AnalyticsSnapshot;
import com.tms.model.MonthlyRequestCount;
import com.tms.model.RequestState;
import com.tms.model.MissionState;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class AnalyticsDAO {

    public AnalyticsSnapshot loadSnapshot() throws SQLException {
        try (var connection = Database.openConnection()) {
            connection.setTransactionIsolation(java.sql.Connection.TRANSACTION_REPEATABLE_READ);
            connection.setReadOnly(true);
            connection.setAutoCommit(false);
            return readSnapshot(connection);
        }
    }

    private AnalyticsSnapshot readSnapshot(java.sql.Connection connection) throws SQLException {
        Map<RequestState, Long> requestsByState = new EnumMap<>(RequestState.class);
        String stateSql = "SELECT state, COUNT(*) AS request_count FROM requests GROUP BY state";
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(stateSql)) {
            while (result.next()) {
                requestsByState.put(RequestState.valueOf(result.getString("state")), result.getLong("request_count"));
            }
        }

        List<MonthlyRequestCount> monthlyRequests = new ArrayList<>();
        String monthlySql = "SELECT DATE_FORMAT(created_at, '%Y-%m') AS month_key, COUNT(*) AS request_count " +
                "FROM requests WHERE created_at >= ? GROUP BY DATE_FORMAT(created_at, '%Y-%m') ORDER BY month_key";
        YearMonth firstMonth = YearMonth.now().minusMonths(11);
        try (PreparedStatement statement = connection.prepareStatement(monthlySql)) {
            statement.setTimestamp(1, Timestamp.valueOf(firstMonth.atDay(1).atStartOfDay()));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    monthlyRequests.add(new MonthlyRequestCount(
                            YearMonth.parse(result.getString("month_key")), result.getLong("request_count")));
                }
            }
        }
        monthlyRequests = AnalyticsSnapshot.completeMonthlyWindow(monthlyRequests, firstMonth, 12);

        BigDecimal confirmedRevenue;
        String revenueSql = "SELECT COALESCE(SUM(amount), 0) AS confirmed_revenue FROM payments WHERE state = 'CONFIRMED'";
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(revenueSql)) {
            if (!result.next()) throw new SQLException("Aucune ligne de résultat pour les paiements confirmés.");
            confirmedRevenue = result.getBigDecimal("confirmed_revenue");
        }

        var missions = new EnumMap<MissionState, Long>(MissionState.class);
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT state, COUNT(*) FROM missions GROUP BY state")) {
            while (rows.next()) missions.put(MissionState.valueOf(rows.getString(1)), rows.getLong(2));
        }
        BigDecimal expenses;
        try (var statement = connection.createStatement();
             var total = statement.executeQuery("SELECT COALESCE(SUM(amount), 0) FROM expenses")) {
            total.next();
            expenses = total.getBigDecimal(1);
        }
        return new AnalyticsSnapshot(requestsByState, monthlyRequests, confirmedRevenue, missions, expenses);
    }
}
