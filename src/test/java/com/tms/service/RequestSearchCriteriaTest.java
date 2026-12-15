package com.tms.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class RequestSearchCriteriaTest {

    @Test
    void trimsKeywordAndTreatsBlankAsNoKeyword() {
        RequestSearchCriteria criteria = new RequestSearchCriteria("  Acme Logistics  ", null, null, null, null);

        assertEquals("Acme Logistics", criteria.getKeyword());
        assertNull(new RequestSearchCriteria("   ", null, null, null, null).getKeyword());
    }

    @Test
    void rejectsAnInvertedCreationDateRange() {
        LocalDate from = LocalDate.of(2026, 6, 2);
        LocalDate to = LocalDate.of(2026, 6, 1);

        assertThrows(IllegalArgumentException.class,
                () -> new RequestSearchCriteria(null, null, null, from, to));
    }

    @Test
    void acceptsInclusiveSameDayRange() {
        LocalDate date = LocalDate.of(2026, 6, 1);

        RequestSearchCriteria criteria = new RequestSearchCriteria(null, null, null, date, date);

        assertEquals(date, criteria.getCreatedFrom());
        assertEquals(date, criteria.getCreatedTo());
    }
}
