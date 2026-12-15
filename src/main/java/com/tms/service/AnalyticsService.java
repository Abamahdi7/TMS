package com.tms.service;

import com.tms.dao.AnalyticsDAO;
import com.tms.model.AnalyticsSnapshot;
import com.tms.util.Session;

import java.sql.SQLException;

public class AnalyticsService {
    private final AnalyticsDAO dao;

    public AnalyticsService() { this(new AnalyticsDAO()); }

    public AnalyticsService(AnalyticsDAO dao) { this.dao = dao; }

    public AnalyticsSnapshot loadSnapshot() throws SQLException {
        Session.requireAuthenticated();
        return dao.loadSnapshot();
    }
}
