package com.tms.controller;

import com.tms.model.*;
import com.tms.service.ExcelWorkbook;
import com.tms.util.Session;
import com.tms.util.UiLanguage;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.stage.FileChooser;

import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static com.tms.util.UiLanguage.text;

final class ExcelExport {
    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private ExcelExport() {}

    static <T> void table(TableView<T> view, String title, String filters) {
        var columns = view.getVisibleLeafColumns();
        if (columns.isEmpty()) return;
        List<List<Object>> rows = new ArrayList<>();
        for (T item : view.getItems()) {
            List<Object> row = new ArrayList<>();
            for (var column : columns) row.add(value(item, column.getId(), column.getCellData(item)));
            rows.add(row);
        }
        save(view, List.of(new ExcelWorkbook.Sheet(text(title), "TMS — " + text(title), filters,
                columns.stream().map(TableColumn::getText).toList(), rows)));
    }

    private static Object value(Object row, String id, Object rendered) {
        if (id == null) return rendered;
        if (row instanceof Client client) {
            if (id.equals("colCreated")) return client.getCreatedAt();
            if (id.equals("colEnded")) return client.getEndedAt();
        } else if (row instanceof Request request) {
            if (id.equals("colDate")) return request.getCreatedAt();
            if (id.equals("colWeight")) return request.getTotalWeight();
            if (id.equals("colState")) return status(request.getState(), request.getState().getLabel());
        } else if (row instanceof Driver driver && id.equals("colValidUntil")) {
            return driver.getLicenseValidUntil();
        } else if (row instanceof Mission mission) {
            return switch (id) {
                case "colReqId" -> mission.getRequest().getId();
                case "colStart" -> mission.getPlannedStart();
                case "colEnd" -> mission.getPlannedEnd();
                case "colArrival" -> mission.getActualArrival();
                case "colWait" -> mission.getWaitingMinutes();
                case "colUnload" -> mission.getUnloadingMinutes();
                case "colState" -> status(mission.getState(), mission.getState().getLabel());
                default -> rendered;
            };
        } else if (row instanceof Payment payment) {
            if (id.equals("colPayReq")) return payment.getRequest().getId();
            if (id.equals("colPayAmount")) return new ExcelWorkbook.Currency(payment.getAmount());
            if (id.equals("colPayState")) return status(payment.getState(), payment.getState().getLabel());
        } else if (row instanceof Expense expense) {
            if (id.equals("colExpAmount")) return new ExcelWorkbook.Currency(expense.getAmount());
            if (id.equals("colExpDate")) return expense.getExpenseDate();
            if (id.equals("colExpMission")) return expense.getMission().getId();
        } else if (row instanceof String[] && id.equals("colDate") && rendered instanceof String timestamp) {
            return LocalDateTime.parse(timestamp, DISPLAY_DATE);
        }
        return rendered;
    }

    private static ExcelWorkbook.Status status(Enum<?> state, String label) {
        return new ExcelWorkbook.Status(state.name(), text(label));
    }

    private static void save(Node owner, List<ExcelWorkbook.Sheet> sheets) {
        try {
            Session.requireAuthenticated();
            var chooser = new FileChooser();
            chooser.setTitle(text("Exporter Excel"));
            chooser.setInitialFileName("TMS-" + LocalDate.now() + ".xlsx");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx"));
            var file = chooser.showSaveDialog(owner.getScene().getWindow());
            if (file == null) return;
            try (var out = Files.newOutputStream(file.toPath())) {
                ExcelWorkbook.write(out, sheets, owner.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT,
                        text("Exporté le") + " " + LocalDateTime.now().format(DISPLAY_DATE), text("Enregistrements"));
            }
        } catch (IOException | RuntimeException error) {
            var alert = new Alert(Alert.AlertType.ERROR, text("Impossible d’exporter le classeur."));
            alert.initOwner(owner.getScene().getWindow());
            alert.showAndWait();
        }
    }
}