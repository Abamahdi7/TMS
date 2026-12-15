package com.tms.service;

import com.tms.model.AnalyticsSnapshot;
import com.tms.model.MonthlyRequestCount;
import com.tms.model.RequestState;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AnalyticsCsvReportTest {

    @Test
    void exportsSnapshotMetricsAndMonthlySeriesAsCsv() {
        AnalyticsSnapshot snapshot = new AnalyticsSnapshot(
                Map.of(RequestState.DRAFT, 2L, RequestState.VALIDATED, 3L),
                List.of(new MonthlyRequestCount(YearMonth.of(2026, 5), 4),
                        new MonthlyRequestCount(YearMonth.of(2026, 6), 1)),
                new BigDecimal("250.00"));

        String csv = AnalyticsCsvReport.toCsv(snapshot);

        assertTrue(csv.contains("Demandes totales,5"));
        assertTrue(csv.contains("Paiements confirmés (MAD),250.00"));
        assertTrue(csv.contains("Brouillon,2"));
        assertTrue(csv.contains("2026-05,4"));
        assertTrue(csv.contains("2026-06,1"));
    }
}
