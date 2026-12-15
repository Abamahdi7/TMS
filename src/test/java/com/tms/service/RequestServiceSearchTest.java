package com.tms.service;

import com.tms.dao.RequestDAO;
import com.tms.model.Role;
import com.tms.model.User;
import com.tms.util.Session;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RequestServiceSearchTest {
    @AfterEach
    void clearSession() {
        Session.end();
    }

    @Test
    void delegatesAdvancedSearchForAnAuthenticatedReader() throws Exception {
        RequestDAO dao = mock(RequestDAO.class);
        RequestService service = new RequestService(dao);
        RequestSearchCriteria criteria = new RequestSearchCriteria("Acme", null, null, null, null);
        User reader = new User();
        reader.getRoles().add(Role.READER);
        Session.start(reader);

        when(dao.search(criteria)).thenReturn(List.of());

        assertTrue(service.searchRequests(criteria).isEmpty());
        verify(dao).search(criteria);
    }

    @Test
    void rejectsSearchWhenTheSessionIsNotAuthenticated() {
        Session.end();
        RequestService service = new RequestService(mock(RequestDAO.class));

        assertThrows(SecurityException.class,
                () -> service.searchRequests(new RequestSearchCriteria(null, null, null, null, null)));
    }
}
