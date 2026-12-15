package com.tms.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AnalyticsSnapshotTest {

    @Test
    void totalsRequestsAcrossAllStatesAndUsesZeroForMissingStates() {
        AnalyticsSnapshot snapshot = new AnalyticsSnapshot(
                Map.of(RequestState.DRAFT, 2L, RequestState.VALIDATED, 3L),
                List.of(new MonthlyRequestCount(YearMonth.of(2026, 6), 5)),
                new BigDecimal("123.45"));

        assertEquals(5L, snapshot.getTotalRequests());
        assertEquals(0L, snapshot.getCount(RequestState.CANCELLED));
        assertEquals(new BigDecimal("123.45"), snapshot.getConfirmedRevenue());
    }

    @Test
    void insertsZeroCountMonthsInTheRequestedWindow() {
        List<MonthlyRequestCount> complete = AnalyticsSnapshot.completeMonthlyWindow(
                List.of(new MonthlyRequestCount(YearMonth.of(2026, 5), 4),
                        new MonthlyRequestCount(YearMonth.of(2026, 7), 2)),
                YearMonth.of(2026, 5), 3);

        assertEquals(List.of(
                new MonthlyRequestCount(YearMonth.of(2026, 5), 4),
                new MonthlyRequestCount(YearMonth.of(2026, 6), 0),
                new MonthlyRequestCount(YearMonth.of(2026, 7), 2)), complete);
    }
}
