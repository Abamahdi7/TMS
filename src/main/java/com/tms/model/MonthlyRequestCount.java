package com.tms.model;

import java.time.YearMonth;
import java.util.Objects;

public record MonthlyRequestCount(YearMonth month, long requests) {
    public MonthlyRequestCount {
        Objects.requireNonNull(month, "month");
        if (requests < 0) throw new IllegalArgumentException("Le nombre de demandes ne peut pas être négatif.");
    }
}
