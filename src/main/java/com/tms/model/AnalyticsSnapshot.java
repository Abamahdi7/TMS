package com.tms.model;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Immutable, database-backed figures shown by the analytics screen. */
public final class AnalyticsSnapshot {
    private final Map<RequestState, Long> requestsByState;
    private final List<MonthlyRequestCount> monthlyRequests;
    private final BigDecimal confirmedRevenue;
    private final Map<MissionState, Long> missionsByState;
    private final BigDecimal expenses;

    public AnalyticsSnapshot(Map<RequestState, Long> requestsByState,
                             List<MonthlyRequestCount> monthlyRequests,
                             BigDecimal confirmedRevenue) {
        this(requestsByState, monthlyRequests, confirmedRevenue, Map.of(), BigDecimal.ZERO);
    }

    public AnalyticsSnapshot(Map<RequestState, Long> requestsByState, List<MonthlyRequestCount> monthlyRequests,
                             BigDecimal confirmedRevenue, Map<MissionState, Long> missionsByState, BigDecimal expenses) {
        this.missionsByState = Map.copyOf(missionsByState);
        this.expenses = expenses;
        Objects.requireNonNull(requestsByState, "requestsByState");
        Objects.requireNonNull(monthlyRequests, "monthlyRequests");
        this.confirmedRevenue = Objects.requireNonNull(confirmedRevenue, "confirmedRevenue");
        EnumMap<RequestState, Long> completeCounts = new EnumMap<>(RequestState.class);
        for (RequestState state : RequestState.values()) {
            long count = requestsByState.getOrDefault(state, 0L);
            if (count < 0) throw new IllegalArgumentException("Les nombres de demandes ne peuvent pas être négatifs.");
            completeCounts.put(state, count);
        }
        this.requestsByState = Map.copyOf(completeCounts);
        this.monthlyRequests = List.copyOf(monthlyRequests);
    }

    public long getCount(RequestState state) { return requestsByState.getOrDefault(state, 0L); }
    public Map<RequestState, Long> getRequestsByState() { return requestsByState; }
    public List<MonthlyRequestCount> getMonthlyRequests() { return monthlyRequests; }
    public long getMissionCount(MissionState state) { return missionsByState.getOrDefault(state, 0L); }
    public BigDecimal getExpenses() { return expenses; }
    public BigDecimal getNetCash() { return confirmedRevenue.subtract(expenses); }
    public BigDecimal getConfirmedRevenue() { return confirmedRevenue; }

    public static List<MonthlyRequestCount> completeMonthlyWindow(List<MonthlyRequestCount> counts,
                                                                   YearMonth firstMonth, int monthCount) {
        Objects.requireNonNull(counts, "counts");
        Objects.requireNonNull(firstMonth, "firstMonth");
        if (monthCount < 0) throw new IllegalArgumentException("Le nombre de mois ne peut pas être négatif.");
        Map<YearMonth, Long> byMonth = new HashMap<>();
        for (MonthlyRequestCount count : counts) byMonth.put(count.month(), count.requests());

        List<MonthlyRequestCount> complete = new ArrayList<>(monthCount);
        for (int index = 0; index < monthCount; index++) {
            YearMonth month = firstMonth.plusMonths(index);
            complete.add(new MonthlyRequestCount(month, byMonth.getOrDefault(month, 0L)));
        }
        return List.copyOf(complete);
    }

    public long getTotalRequests() {
        return requestsByState.values().stream().mapToLong(Long::longValue).sum();
    }
}
