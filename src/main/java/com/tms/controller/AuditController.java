package com.tms.controller;

import com.tms.dao.AuditDAO;
import com.tms.util.UiLanguage;
import javafx.scene.control.Label;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

public class AuditController {

    @FXML private TableView<String[]> auditTable;
    @FXML private javafx.scene.control.TextField auditFilter;
    private final javafx.collections.ObservableList<String[]> auditRows = FXCollections.observableArrayList();
    @FXML private TableColumn<String[], String> colDate, colUser, colAction, colEntity, colId, colOld, colNew;

    private final AuditDAO dao = new AuditDAO();

    @FXML
    public void initialize() {
        colDate.setCellValueFactory(data -> new SimpleStringProperty(data.getValue()[0]));
        colUser.setCellValueFactory(data -> UiLanguage.binding(data.getValue()[1]));
        colAction.setCellValueFactory(data -> UiLanguage.binding(action(data.getValue()[2])));
        colEntity.setCellValueFactory(data -> UiLanguage.binding(entity(data.getValue()[3])));
        colId.setCellValueFactory(data -> new SimpleStringProperty(data.getValue()[4]));
        colOld.setCellValueFactory(data -> UiLanguage.binding(value(data.getValue()[5])));
        colNew.setCellValueFactory(data -> UiLanguage.binding(value(data.getValue()[6])));

        var filtered = new javafx.collections.transformation.FilteredList<>(auditRows);
        var sorted = new javafx.collections.transformation.SortedList<>(filtered);
        sorted.comparatorProperty().bind(auditTable.comparatorProperty());
        auditTable.setItems(sorted);
        auditFilter.textProperty().addListener((observable, old, value) -> {
            String query = value.strip().toLowerCase(java.util.Locale.ROOT);
            filtered.setPredicate(row -> java.util.stream.Stream.concat(java.util.Arrays.stream(row),
                    java.util.stream.Stream.of(UiLanguage.text(action(row[2])), UiLanguage.text(entity(row[3]))))
                    .filter(java.util.Objects::nonNull)
                    .anyMatch(field -> field.toLowerCase(java.util.Locale.ROOT).contains(query)));
        });
        loadData();
    }

    private String action(String value) {
        if (value == null) return "—";
        return switch (value) {
            case "CREATE_MISSION" -> "Mission créée";
            case "MISSION_STATE_CHANGE" -> "Changement d’état de mission";
            case "PAYMENT_CONFIRM" -> "Paiement confirmé";
            case "PAYMENT_REJECT" -> "Paiement rejeté";
            case "ADD_EXPENSE" -> "Ajout de dépense";
            case "UPDATE_EXPENSE" -> "Modification de dépense";
            case "DELETE_EXPENSE" -> "Suppression de dépense";
            case "UPDATE_PAYMENT" -> "Modification de paiement";
            case "DELETE_PAYMENT" -> "Suppression de paiement";
            case "UPDATE_MISSION" -> "Modification de mission";
            case "DELETE_MISSION" -> "Suppression de mission";
            case "CREATE_CLIENT" -> "Création de client";
            case "UPDATE_CLIENT" -> "Modification de client";
            case "ARCHIVE_CLIENT" -> "Archivage de client";
            case "REACTIVATE_CLIENT" -> "Réactivation de client";
            case "CREATE_VEHICLE" -> "Création de véhicule";
            case "UPDATE_VEHICLE" -> "Modification de véhicule";
            case "CREATE_DRIVER" -> "Création de chauffeur";
            case "UPDATE_DRIVER" -> "Modification de chauffeur";
            case "CREATE_REQUEST" -> "Création de demande";
            case "UPDATE_REQUEST" -> "Modification de demande";
            case "REQUEST_STATE_CHANGE" -> "Changement d’état de demande";
            case "PERMANENT_DELETE" -> "Suppression définitive";
            default -> value.replace('_', ' ');
        };
    }

    private String value(String raw) {
        if (raw == null) return "—";
        String code = raw.startsWith("State: ") ? raw.substring(7) : raw;
        for (var state : com.tms.model.MissionState.values()) {
            if (state.name().equals(code)) return state.getLabel();
        }
        for (var state : com.tms.model.PaymentState.values()) {
            if (state.name().equals(code)) return state.getLabel();
        }
        return raw;
    }

    private String entity(String value) {
        if (value == null) return "—";
        return switch (value) {
            case "Expense" -> "Dépense";
            case "Payment" -> "Paiement";
            default -> value;
        };
    }

    public void loadData() {
        try {
            com.tms.util.Session.requireAuthenticated();
            auditRows.setAll(dao.findAllLogs());
            Label empty = new Label();
            empty.textProperty().bind(UiLanguage.binding("Aucune entrée"));
            auditTable.setPlaceholder(empty);
        } catch (Exception e) {
            Label error = new Label();
            error.textProperty().bind(UiLanguage.binding("Journal indisponible"));
            auditTable.setPlaceholder(error);
            auditRows.clear();
        }
    }

    @FXML private void exportAudit() {
        ExcelExport.table(auditTable, "Journal d'Audit", auditFilter.getText());
    }
}