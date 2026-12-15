package com.tms.dao;

import com.tms.service.RequestSearchCriteria;

import java.sql.Date;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds a parameterized SQL query so optional filters remain index-friendly. */
record RequestSearchQuery(String sql, List<Object> parameters) {
    private static final int RESULT_LIMIT = 500;

    RequestSearchQuery {
        parameters = List.copyOf(parameters);
    }

    static RequestSearchQuery from(RequestSearchCriteria criteria) {
        StringBuilder sql = new StringBuilder(
                "SELECT r.id, r.type, r.state, r.created_at, r.load_description, r.quantity, r.weight_per_item, " +
                "c.id AS c_id, c.name AS c_name, c.phone AS c_phone " +
                "FROM requests r JOIN clients c ON r.client_id = c.id WHERE 1 = 1");
        List<Object> parameters = new ArrayList<>();

        if (criteria.getKeyword() != null) {
            String pattern = "%" + criteria.getKeyword().toLowerCase(Locale.ROOT) + "%";
            sql.append(" AND (CAST(r.id AS CHAR) LIKE ? OR LOWER(c.name) LIKE ? " +
                    "OR LOWER(COALESCE(r.load_description, '')) LIKE ?)");
            parameters.add(pattern);
            parameters.add(pattern);
            parameters.add(pattern);
        }
        if (criteria.getType() != null) {
            sql.append(" AND r.type = ?");
            parameters.add(criteria.getType().name());
        }
        if (criteria.getState() != null) {
            sql.append(" AND r.state = ?");
            parameters.add(criteria.getState().name());
        }
        if (criteria.getCreatedFrom() != null) {
            sql.append(" AND r.created_at >= ?");
            parameters.add(Date.valueOf(criteria.getCreatedFrom()));
        }
        if (criteria.getCreatedTo() != null) {
            sql.append(" AND r.created_at < ?");
            parameters.add(Date.valueOf(criteria.getCreatedTo().plusDays(1)));
        }

        sql.append(" ORDER BY r.created_at DESC LIMIT ").append(RESULT_LIMIT);
        return new RequestSearchQuery(sql.toString(), parameters);
    }
}
