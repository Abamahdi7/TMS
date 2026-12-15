package com.tms.service;

import com.tms.model.RequestState;
import com.tms.model.RequestType;

import java.time.LocalDate;

/** Immutable filters for the request search screen. */
public final class RequestSearchCriteria {
    private final String keyword;
    private final RequestType type;
    private final RequestState state;
    private final LocalDate createdFrom;
    private final LocalDate createdTo;

    public RequestSearchCriteria(String keyword, RequestType type, RequestState state,
                                 LocalDate createdFrom, LocalDate createdTo) {
        String normalizedKeyword = keyword == null ? null : keyword.trim();
        this.keyword = normalizedKeyword == null || normalizedKeyword.isEmpty() ? null : normalizedKeyword;
        this.type = type;
        this.state = state;
        this.createdFrom = createdFrom;
        this.createdTo = createdTo;

        if (createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo)) {
            throw new IllegalArgumentException("La date de début doit être antérieure ou égale à la date de fin.");
        }
    }

    public String getKeyword() { return keyword; }
    public RequestType getType() { return type; }
    public RequestState getState() { return state; }
    public LocalDate getCreatedFrom() { return createdFrom; }
    public LocalDate getCreatedTo() { return createdTo; }
}
