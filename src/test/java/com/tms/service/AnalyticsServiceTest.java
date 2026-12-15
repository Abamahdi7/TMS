package com.tms.service;

import com.tms.dao.AnalyticsDAO;
import com.tms.model.AnalyticsSnapshot;
import com.tms.model.Role;
import com.tms.model.User;
import com.tms.util.Session;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AnalyticsServiceTest {
    @AfterEach
    void clearSession() { Session.end(); }

    @Test
    void returnsDatabaseSnapshotToAuthenticatedUser() throws Exception {
        AnalyticsDAO dao = mock(AnalyticsDAO.class);
        AnalyticsService service = new AnalyticsService(dao);
        AnalyticsSnapshot snapshot = new AnalyticsSnapshot(Map.of(), List.of(), BigDecimal.ZERO);
        User reader = new User();
        reader.getRoles().add(Role.READER);
        Session.start(reader);
        when(dao.loadSnapshot()).thenReturn(snapshot);

        assertSame(snapshot, service.loadSnapshot());
        verify(dao).loadSnapshot();
    }

    @Test
    void blocksAnalyticsWhenSessionIsExpiredOrAbsent() {
        Session.end();
        AnalyticsService service = new AnalyticsService(mock(AnalyticsDAO.class));

        assertThrows(SecurityException.class, service::loadSnapshot);
    }
}
