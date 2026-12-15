package com.tms.controller;

import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import java.util.Locale;
import java.util.function.Function;

final class StatusPresentation {
    private StatusPresentation() {}

    static String style(Enum<?> state) {
        return "status-" + switch (state.name().toUpperCase(Locale.ROOT)) {
            case "DRAFT" -> "neutral";
            case "VALIDATED", "PLANNED" -> "info";
            case "CLOSED", "DONE" -> "success";
            case "CANCELLED" -> "danger";
            case "WAITING" -> "warning";
            case "IN_PROGRESS" -> "progress";
            case "ARRIVED" -> "arrival";
            case "UNLOADING" -> "unloading";
            default -> "neutral";
        };
    }

    static <T> void apply(TableView<T> table, Function<T, Enum<?>> state) {
        table.getStyleClass().add("status-table");
        table.setRowFactory(view -> new TableRow<>() {
            private String statusStyle;

            @Override
            protected void updateItem(T value, boolean empty) {
                super.updateItem(value, empty);
                if (statusStyle != null) getStyleClass().remove(statusStyle);
                statusStyle = empty || value == null || state.apply(value) == null
                        ? null : style(state.apply(value));
                if (statusStyle != null) getStyleClass().add(statusStyle);
            }
        });
    }
}