package com.tms.controller;

import com.tms.model.Request;
import com.tms.model.RequestState;
import com.tms.model.RequestType;
import com.tms.service.RequestSearchCriteria;
import com.tms.service.RequestService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.util.StringConverter;

import java.time.format.DateTimeFormatter;
import java.util.List;

public class SearchController {

    @FXML private TextField searchField;
    private String exportFilters = "";
    @FXML private ComboBox<RequestType> typeFilter;
    @FXML private ComboBox<RequestState> stateFilter;
    @FXML private DatePicker createdFromPicker;
    @FXML private DatePicker createdToPicker;
    @FXML private Label feedbackLabel;
    @FXML private TableView<Request> searchTable;
    @FXML private TableColumn<Request, Integer> colId;
    @FXML private TableColumn<Request, String> colClient, colType, colState, colWeight, colDate;

    private final RequestService service = new RequestService();

    @FXML
    public void initialize() {
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colClient.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getClient().getName()));
        colType.setCellValueFactory(c -> com.tms.util.UiLanguage.binding(c.getValue().getType().getLabel()));
        StatusPresentation.apply(searchTable, Request::getState);
        colState.setCellValueFactory(c -> com.tms.util.UiLanguage.binding(c.getValue().getState().getLabel()));
        colWeight.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                c.getValue().getTotalWeight() != null ? c.getValue().getTotalWeight() + " kg" : "Inconnu"));

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        colDate.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                c.getValue().getCreatedAt() == null ? "—" : c.getValue().getCreatedAt().format(fmt)));

        typeFilter.setItems(FXCollections.observableArrayList(RequestType.values()));
        typeFilter.setConverter(new StringConverter<>() {
            @Override public String toString(RequestType value) { return value == null ? "Tous les types" : value.getLabel(); }
            @Override public RequestType fromString(String value) { return null; }
        });
        stateFilter.setItems(FXCollections.observableArrayList(RequestState.values()));
        stateFilter.setConverter(new StringConverter<>() {
            @Override public String toString(RequestState value) { return value == null ? "Tous les états" : value.getLabel(); }
            @Override public RequestState fromString(String value) { return null; }
        });

        installDetailsContextMenu();
        loadData();
    }

    private void installDetailsContextMenu() {
        MenuItem details = new MenuItem("Afficher les détails");
        details.setOnAction(event -> showSelectedRequest());
        ContextMenu menu = new ContextMenu(details);
        searchTable.setRowFactory(table -> {
            TableRow<Request> row = new TableRow<>();
            row.setOnContextMenuRequested(event -> {
                if (!row.isEmpty()) {
                    searchTable.getSelectionModel().select(row.getItem());
                    menu.show(row, event.getScreenX(), event.getScreenY());
                }
            });
            return row;
        });
    }

    private void showSelectedRequest() {
        Request request = searchTable.getSelectionModel().getSelectedItem();
        if (request == null) return;

        String details = "Client : " + request.getClient().getName() + "\n" +
                "Type : " + request.getType().getLabel() + "\n" +
                "État : " + request.getState().getLabel() + "\n" +
                "Marchandise : " + (request.getLoadDescription() == null ? "Non renseignée" : request.getLoadDescription()) + "\n" +
                "Poids total : " + (request.getTotalWeight() == null ? "Inconnu" : request.getTotalWeight() + " kg");
        Alert dialog = new Alert(Alert.AlertType.INFORMATION);
        dialog.setTitle("Demande #" + request.getId());
        dialog.setHeaderText("Détails de la demande");
        dialog.setContentText(details);
        dialog.showAndWait();
    }

    public void loadData() {
        runSearch();
    }

    @FXML
    private void handleSearch() {
        runSearch();
    }

    private void runSearch() {
        try {
            RequestSearchCriteria criteria = new RequestSearchCriteria(
                    searchField.getText(), typeFilter.getValue(), stateFilter.getValue(),
                    createdFromPicker.getValue(), createdToPicker.getValue());
            List<Request> results = service.searchRequests(criteria);
            exportFilters = java.util.stream.Stream.of(
                criteria.getKeyword(), criteria.getType() == null ? null : com.tms.util.UiLanguage.text(criteria.getType().getLabel()),
                criteria.getState() == null ? null : com.tms.util.UiLanguage.text(criteria.getState().getLabel()),
                criteria.getCreatedFrom() == null ? null : "≥ " + criteria.getCreatedFrom(),
                criteria.getCreatedTo() == null ? null : "≤ " + criteria.getCreatedTo())
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.joining(" · "));
            DemoColumn.refresh(searchTable, "requests", Request::getId);
            searchTable.setItems(FXCollections.observableArrayList(results));
            feedbackLabel.setText(com.tms.util.UiLanguage.text("%d résultat(s) (limite de 500)").formatted(results.size()));
        } catch (IllegalArgumentException e) {
            feedbackLabel.setText(e.getMessage());
        } catch (SecurityException e) {
            feedbackLabel.setText("Votre session a expiré. Veuillez vous reconnecter.");
        } catch (Exception e) {
            feedbackLabel.setText("Recherche impossible. Vérifiez la connexion à la base de données.");
        }
    }

    @FXML
    private void handleReset() {
        searchField.clear();
        typeFilter.getSelectionModel().clearSelection();
        stateFilter.getSelectionModel().clearSelection();
        createdFromPicker.setValue(null);
        createdToPicker.setValue(null);
        runSearch();
    }

    @FXML private void exportSearch() {
        ExcelExport.table(searchTable, "Résultats", exportFilters);
    }
}