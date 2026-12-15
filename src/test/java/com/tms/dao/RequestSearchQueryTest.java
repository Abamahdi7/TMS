package com.tms.dao;

import com.tms.model.RequestState;
import com.tms.model.RequestType;
import com.tms.service.RequestSearchCriteria;
import org.junit.jupiter.api.Test;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RequestSearchQueryTest {

    @Test
    void buildsOneParameterizedPredicateForEachSuppliedFilter() {
        RequestSearchCriteria criteria = new RequestSearchCriteria(
                "  NORTH  ", RequestType.TRANSPORT_ONLY, RequestState.VALIDATED,
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30));

        RequestSearchQuery query = RequestSearchQuery.from(criteria);

        assertTrue(query.sql().contains("LOWER(c.name) LIKE ?"));
        assertTrue(query.sql().contains("r.type = ?"));
        assertTrue(query.sql().contains("r.state = ?"));
        assertTrue(query.sql().contains("r.created_at >= ?"));
        assertTrue(query.sql().contains("r.created_at < ?"));
        assertEquals(List.of("%north%", "%north%", "%north%", "TRANSPORT_ONLY", "VALIDATED",
                Date.valueOf("2026-06-01"), Date.valueOf("2026-07-01")), query.parameters());
    }

    @Test
    void omitsUnusedFiltersInsteadOfAddingNullComparisons() {
        RequestSearchQuery query = RequestSearchQuery.from(
                new RequestSearchCriteria(null, null, null, null, null));

        assertFalse(query.sql().contains(" LIKE ?"));
        assertFalse(query.sql().contains("r.type = ?"));
        assertFalse(query.sql().contains("r.state = ?"));
        assertEquals(List.of(), query.parameters());
    }
}
