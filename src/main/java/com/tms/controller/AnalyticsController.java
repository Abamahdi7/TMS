package com.tms.controller;

import com.tms.model.AnalyticsSnapshot;
import com.tms.model.MonthlyRequestCount;
import com.tms.model.RequestState;
import com.tms.service.AnalyticsCsvReport;
import com.tms.dao.AnalyticsExportDAO;
import com.tms.service.AnalyticsDashboardReport;
import javafx.scene.control.DatePicker;
import com.tms.util.UiLanguage;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.stage.FileChooser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;

public class AnalyticsController {
    @FXML private Label totalRequestsLabel;
    @FXML private Label validatedRequestsLabel;
    @FXML private Label confirmedRevenueLabel;
    @FXML private Label statusLabel;
    @FXML private Label cashSummary;
    @FXML private BarChart<String, Number> stateChart;
    @FXML private LineChart<String, Number> monthlyChart;

    private final AnalyticsExportDAO data = new AnalyticsExportDAO();
    @FXML private DatePicker periodFrom, periodThrough;
    private AnalyticsExportDAO.Dataset currentDataset;
    private AnalyticsSnapshot currentSnapshot;

    @FXML
    public void initialize() {
        periodFrom.setValue(LocalDate.now().minusMonths(11).withDayOfMonth(1));
        periodThrough.setValue(LocalDate.now());
        stateChart.setAnimated(false);
        monthlyChart.setAnimated(false);
        stateChart.setLegendVisible(false);
    }

    @FXML
    public void refreshData() {
        currentSnapshot = null;
        currentDataset = null;
        cashSummary.setText("");
        totalRequestsLabel.setText("—");
        validatedRequestsLabel.setText("—");
        confirmedRevenueLabel.setText("—");
        stateChart.getData().clear();
        monthlyChart.getData().clear();
        try {
            currentDataset = data.load(new AnalyticsExportDAO.Period(periodFrom.getValue(), periodThrough.getValue()));
            currentSnapshot = AnalyticsDashboardReport.snapshot(currentDataset);
            totalRequestsLabel.setText(Long.toString(currentSnapshot.getTotalRequests()));
            validatedRequestsLabel.setText(Long.toString(currentSnapshot.getCount(RequestState.VALIDATED)));
            confirmedRevenueLabel.setText(currentSnapshot.getConfirmedRevenue().toPlainString());
            cashSummary.setText(com.tms.util.UiLanguage.text("Dépenses et solde net : %s MAD / %s MAD").formatted(currentSnapshot.getExpenses(), currentSnapshot.getNetCash()));
            renderStateChart(currentSnapshot);
            renderMonthlyChart(currentSnapshot.getMonthlyRequests());
            long drafts = currentSnapshot.getCount(RequestState.DRAFT);
            long cancelled = currentSnapshot.getCount(RequestState.CANCELLED);
            long closed = currentSnapshot.getCount(RequestState.CLOSED);
            statusLabel.setText(currentSnapshot.getTotalRequests() == 0 ? com.tms.util.UiLanguage.text("Aucune demande à analyser.")
                    : com.tms.util.UiLanguage.text("Non validées (brouillons actifs) %d · Annulées %d · Clôturées %d").formatted(drafts, cancelled, closed));
        } catch (IllegalArgumentException e) {
            statusLabel.setText(UiLanguage.text(e.getMessage()));
        } catch (SecurityException e) {
            statusLabel.setText("Votre session a expiré. Veuillez vous reconnecter.");
        } catch (Exception e) {
            statusLabel.setText("Impossible de charger les statistiques. Vérifiez la connexion à la base de données.");
        }
    }

    private void renderStateChart(AnalyticsSnapshot snapshot) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (RequestState state : RequestState.values()) {
            var point = new XYChart.Data<String, Number>(com.tms.util.UiLanguage.text(state.getLabel()), snapshot.getCount(state));
            point.nodeProperty().addListener((observable, previous, node) -> {
                if (node != null) node.getStyleClass().add(StatusPresentation.style(state));
            });
            series.getData().add(point);
        }
        stateChart.getData().setAll(List.of(series));
    }

    private void renderMonthlyChart(List<MonthlyRequestCount> monthlyCounts) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(com.tms.util.UiLanguage.text("Demandes créées"));
        for (MonthlyRequestCount count : monthlyCounts) {
            series.getData().add(new XYChart.Data<>(count.month().toString(), count.requests()));
        }
        monthlyChart.getData().setAll(List.of(series));
    }

    @FXML
    private void exportReport() {
        refreshData();
        if (currentSnapshot == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Exporter le rapport analytique");
        chooser.setInitialFileName("tms-analytics-" + LocalDate.now() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV (*.csv)", "*.csv"));
        var file = chooser.showSaveDialog(statusLabel.getScene().getWindow());
        if (file == null) return;

        try {
            Files.writeString(file.toPath(), AnalyticsCsvReport.toCsv(currentSnapshot), StandardCharsets.UTF_8);
            statusLabel.setText("Rapport exporté : " + file.getName());
        } catch (IOException e) {
            statusLabel.setText("Échec de l'export du rapport.");
        }
    }

    @FXML private void exportExcel() {
        refreshData();
        if (currentDataset == null) return;
        FileChooser chooser = new FileChooser();
        chooser.setTitle(UiLanguage.text("Exporter le tableau de bord Excel"));
        chooser.setInitialFileName("TMS-Analytics-" + currentDataset.period().from() + "_" + currentDataset.period().through() + ".xlsx");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx"));
        var file = chooser.showSaveDialog(statusLabel.getScene().getWindow());
        if (file == null) return;
        try {
            AnalyticsDashboardReport.write(Files.newOutputStream(file.toPath()), currentDataset,
                    java.time.LocalDateTime.now(), statusLabel.getEffectiveNodeOrientation() == javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);
            statusLabel.setText(UiLanguage.text("Classeur exporté") + " · " + file.getName());
        } catch (IOException | RuntimeException error) {
            statusLabel.setText(UiLanguage.text("Impossible d’exporter le classeur."));
        }
    }
}