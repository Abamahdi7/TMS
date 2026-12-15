package com.tms.service;

import com.tms.model.AnalyticsSnapshot;
import com.tms.model.RequestState;

import java.util.Objects;

/** Formats an analytics snapshot as RFC-4180-style UTF-8 CSV text. */
public final class AnalyticsCsvReport {
    private AnalyticsCsvReport() {}

    public static String toCsv(AnalyticsSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        StringBuilder csv = new StringBuilder();
        appendRow(csv, "Rapport analytique TMS");
        appendRow(csv, "Indicateur", "Valeur");
        appendRow(csv, "Demandes totales", Long.toString(snapshot.getTotalRequests()));
        appendRow(csv, "Paiements confirmés (MAD)", snapshot.getConfirmedRevenue().toPlainString());
        appendRow(csv);
        appendRow(csv, "Demandes par statut", "Nombre");
        for (RequestState state : RequestState.values()) {
            appendRow(csv, state.getLabel(), Long.toString(snapshot.getCount(state)));
        }
        appendRow(csv);
        appendRow(csv, "Mois", "Demandes créées");
        snapshot.getMonthlyRequests().forEach(month ->
                appendRow(csv, month.month().toString(), Long.toString(month.requests())));
        return csv.toString();
    }

    private static void appendRow(StringBuilder csv, String... fields) {
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) csv.append(',');
            String field = fields[i] == null ? "" : fields[i];
            boolean needsQuotes = field.contains(",") || field.contains("\"") || field.contains("\n") || field.contains("\r");
            if (needsQuotes) csv.append('"').append(field.replace("\"", "\"\"")).append('"');
            else csv.append(field);
        }
        csv.append("\r\n");
    }
}
