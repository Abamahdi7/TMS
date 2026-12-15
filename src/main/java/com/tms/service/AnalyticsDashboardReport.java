package com.tms.service;

import com.tms.dao.AnalyticsExportDAO.Dataset;
import com.tms.dao.AnalyticsExportDAO.Entry;
import com.tms.model.MissionState;
import com.tms.model.PaymentState;
import com.tms.model.RequestState;
import com.tms.service.ExcelWorkbook.*;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public final class AnalyticsDashboardReport {
    private static final String REQUESTS = "Analyse des demandes";
    private static final String MISSIONS = "Analyse des missions";
    private static final String FINANCE = "Analyse financière";
    private static final String DETAILS = "Données détaillées";
    private AnalyticsDashboardReport() {}

    public static void write(OutputStream destination, Dataset dataset, LocalDateTime exportedAt, boolean rtl) throws IOException {
        List<Entry> entries = dataset.entries();
        var requests = entries.stream().filter(row -> row.kind().equals("REQUEST")).toList();
        var missions = entries.stream().filter(row -> row.kind().equals("MISSION")).toList();
        var payments = entries.stream().filter(row -> row.kind().equals("PAYMENT")).toList();
        var expenses = entries.stream().filter(row -> row.kind().equals("EXPENSE")).toList();
        BigDecimal receipts = amount(payments.stream().filter(row -> "CONFIRMED".equals(row.status())).toList());
        BigDecimal allPayments = amount(payments);
        BigDecimal costs = amount(expenses);
        BigDecimal net = receipts.subtract(costs);
        var formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        String period = "Période du " + dataset.period().from().format(formatter) + " au " + dataset.period().through().format(formatter);
        String timestamp = "Exporté le " + exportedAt.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));

        List<String> stateLabels = Arrays.stream(RequestState.values()).map(RequestState::getLabel).toList();
        List<Number> stateCounts = Arrays.stream(RequestState.values()).map(state -> (Number)count(requests, state.name())).toList();
        var months = new ArrayList<String>();
        var monthlyCounts = new ArrayList<Number>();
        var counts = requests.stream().collect(java.util.stream.Collectors.groupingBy(row -> YearMonth.from(row.date()),
                java.util.stream.Collectors.counting()));
        YearMonth last = YearMonth.from(dataset.period().through());
        for (YearMonth month = YearMonth.from(dataset.period().from()); !month.isAfter(last); month = month.plusMonths(1)) {
            months.add(month.toString());
            monthlyCounts.add(counts.getOrDefault(month, 0L));
        }

        List<List<Object>> requestRows = new ArrayList<>();
        for (int row = 0; row < Math.max(months.size(), stateLabels.size()); row++) {
            boolean hasState = row < stateLabels.size();
            boolean hasMonth = row < months.size();
            Number n = hasState ? stateCounts.get(row) : null;
            requestRows.add(Arrays.asList(hasState ? new Status(RequestState.values()[row].name(), stateLabels.get(row)) : null,
                    n, hasState ? percent(n.longValue(), requests.size()) : null,
                    hasMonth ? months.get(row) : null, hasMonth ? monthlyCounts.get(row) : null));
        }
        List<List<Object>> missionRows = Arrays.stream(MissionState.values()).map(state -> {
            long n = count(missions,state.name());
            return List.<Object>of(new Status(state.name(),state.getLabel()),n,percent(n,missions.size()));
        }).toList();
        List<String> financeLabels = List.of("Encaissements confirmés", "Dépenses enregistrées", "Solde net", "Paiements tous états");
        List<BigDecimal> financeValues = List.of(receipts,costs,net,allPayments);
        List<List<Object>> financeRows = new ArrayList<>();
        for (int row = 0; row < Math.max(financeLabels.size(),PaymentState.values().length); row++) {
            PaymentState state = PaymentState.values()[row];
            var byState = payments.stream().filter(payment -> state.name().equals(payment.status())).toList();
            financeRows.add(Arrays.asList(row < financeLabels.size() ? financeLabels.get(row) : null,
                    row < financeValues.size() ? new Currency(financeValues.get(row)) : null,
                    new Status(state.name(),state.getLabel()),byState.size(),new Currency(amount(byState))));
        }
        List<List<Object>> details = entries.stream().map(row -> Arrays.<Object>asList(kind(row.kind()),row.id(),row.request(),
                row.mission(),row.date(),row.client(),row.description(),state(row),
                row.amount() == null ? null : new Currency(row.amount()),row.quantity(),row.weight())).toList();

        Dashboard dashboard = new Dashboard("Tableau de bord", "TMS | Tableau de bord analytique", period,
                List.of(new Card("Demandes", requests.size()), new Card("Missions", missions.size()),
                        new Card("Paiements • nombre", payments.size()), new Card("Paiements • montant total", new Currency(allPayments)),
                        new Card("Encaissements confirmés", new Currency(receipts)), new Card("Solde net", new Currency(net))),
                List.of(
                        new Chart("Répartition des demandes", "bar", REQUESTS, "A", "B", stateLabels, stateCounts, 0, 8, 6, 23),
                        new Chart("Évolution mensuelle des demandes", "line", REQUESTS, "D", "E", months, monthlyCounts, 6, 8, 13, 23),
                        new Chart("Encaissements, dépenses et solde", "bar", FINANCE, "A", "B", financeLabels.subList(0,3),
                                new ArrayList<Number>(financeValues.subList(0,3)), 0, 24, 13, 39)));
        ExcelWorkbook.write(destination, List.of(
                new Sheet(REQUESTS,"TMS | Demandes",period,List.of("État","Demandes","Part","Mois","Demandes créées"),requestRows),
                new Sheet(MISSIONS,"TMS | Missions",period,List.of("État","Missions","Part"),missionRows),
                new Sheet(FINANCE,"TMS | Finance (MAD)",period,List.of("Indicateur","Montant","État du paiement","Nombre","Montant par état"),financeRows),
                new Sheet(DETAILS,"TMS | Données détaillées",period,List.of("Type","Identifiant","Demande","Mission","Date de référence",
                        "Client","Description","État","Montant (MAD)","Quantité","Poids total (kg)"),details)),
                rtl,timestamp,"Lignes",dashboard);
    }

    public static com.tms.model.AnalyticsSnapshot snapshot(Dataset dataset) {
        var requests = dataset.entries().stream().filter(e -> "REQUEST".equals(e.kind())).toList();
        var missions = dataset.entries().stream().filter(e -> "MISSION".equals(e.kind())).toList();
        var requestsByState = new java.util.EnumMap<RequestState, Long>(RequestState.class);
        for (RequestState state : RequestState.values()) requestsByState.put(state, count(requests, state.name()));
        var missionsByState = new java.util.EnumMap<MissionState, Long>(MissionState.class);
        for (MissionState state : MissionState.values()) missionsByState.put(state, count(missions, state.name()));
        YearMonth first = YearMonth.from(dataset.period().from());
        int number = Math.toIntExact(java.time.temporal.ChronoUnit.MONTHS.between(first,
                YearMonth.from(dataset.period().through()))) + 1;
        var monthly = requests.stream().collect(java.util.stream.Collectors.groupingBy(
                e -> YearMonth.from(e.date()), java.util.stream.Collectors.counting())).entrySet().stream()
                .map(e -> new com.tms.model.MonthlyRequestCount(e.getKey(), e.getValue())).toList();
        var revenue = amount(dataset.entries().stream().filter(e -> "PAYMENT".equals(e.kind()) && "CONFIRMED".equals(e.status())).toList());
        var expenses = amount(dataset.entries().stream().filter(e -> "EXPENSE".equals(e.kind())).toList());
        return new com.tms.model.AnalyticsSnapshot(requestsByState,
                com.tms.model.AnalyticsSnapshot.completeMonthlyWindow(monthly, first, number), revenue, missionsByState, expenses);
    }

    private static long count(List<Entry> rows, String state) {
        return rows.stream().filter(row -> state.equals(row.status())).count();
    }

    private static BigDecimal amount(List<Entry> rows) {
        return rows.stream().map(Entry::amount).filter(Objects::nonNull).reduce(BigDecimal.ZERO,BigDecimal::add);
    }

    private static Percent percent(long numerator, long denominator) {
        return new Percent(denominator == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator),MathContext.DECIMAL64));
    }

    private static String kind(String code) {
        return switch (code) {
            case "REQUEST" -> "Demande";
            case "MISSION" -> "Mission";
            case "PAYMENT" -> "Paiement";
            default -> "Dépense";
        };
    }

    private static Status state(Entry row) {
        if (row.status() == null) return null;
        String label = switch (row.kind()) {
            case "REQUEST" -> RequestState.valueOf(row.status()).getLabel();
            case "MISSION" -> MissionState.valueOf(row.status()).getLabel();
            default -> PaymentState.valueOf(row.status()).getLabel();
        };
        return new Status(row.status(), label);
    }
}