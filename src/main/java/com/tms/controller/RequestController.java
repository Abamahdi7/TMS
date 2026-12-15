package com.tms.controller;

import com.tms.dao.ClientDAO;
import com.tms.model.Client;
import com.tms.model.Request;
import com.tms.model.RequestType;
import com.tms.service.RequestService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.util.StringConverter;

import java.time.format.DateTimeFormatter;

public class RequestController {

    @FXML private TableView<Request> requestTable;
    @FXML private TableColumn<Request, Integer> colId;
    @FXML private TableColumn<Request, String> colClient, colType, colState, colDate, colWeight;

    @FXML private ComboBox<Client> clientCombo;
    @FXML private ComboBox<RequestType> typeCombo;
    @FXML private Label errorLabel;

    // F4 Fields
    @FXML private TextField loadDescField, quantityField, weightField;

    @FXML private Label requestTitle;
    @FXML private Button requestSave;
    private InlineForm form;
    private int editingId;
    private final RequestService service = new RequestService();
    private final ClientDAO clientDAO = new ClientDAO();

    @FXML
    public void initialize() {
        form = new InlineForm((javafx.scene.layout.VBox) requestTitle.getParent(), requestTitle, requestSave, this::resetForm);
        // Setup Table
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colClient.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getClient().getName()));
        colType.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getType().getLabel()));
        colState.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getState().getLabel()));

        // F4: Display calculated weight or "Inconnu" (never 0)
        colWeight.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                cell.getValue().getTotalWeight() != null ? cell.getValue().getTotalWeight() + " kg" : "Inconnu"
        ));

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        colDate.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getCreatedAt().format(formatter)));

        // Setup Combos
        typeCombo.setItems(FXCollections.observableArrayList(RequestType.values()));
        typeCombo.setCellFactory(list -> requestTypeCell());
        typeCombo.setButtonCell(requestTypeCell());

        clientCombo.setConverter(new StringConverter<Client>() {
            @Override
            public String toString(Client client) {
                return client == null ? "" : client.getName();
            }
            @Override
            public Client fromString(String string) { return null; }
        });

        StatusPresentation.apply(requestTable, Request::getState);
        refreshClientCombo();
        refreshTable();
    }

    private ListCell<RequestType> requestTypeCell() {
        return new ListCell<>() {
            @Override protected void updateItem(RequestType type, boolean empty) {
                super.updateItem(type, empty);
                textProperty().unbind();
                if (empty || type == null) setText(null);
                else textProperty().bind(com.tms.util.UiLanguage.binding(type.getLabel()));
            }
        };
    }

    public void refreshClientCombo() {
        try {
            Client currentSelection = clientCombo.getValue();
            clientCombo.setItems(FXCollections.observableArrayList(clientDAO.findAllActive()));
            if (currentSelection != null) {
                clientCombo.getItems().stream().filter(client -> client.getId() == currentSelection.getId())
                        .findFirst().ifPresentOrElse(clientCombo.getSelectionModel()::select,
                                clientCombo.getSelectionModel()::clearSelection);
            }
        } catch (Exception e) {
            errorLabel.setText("Erreur lors du chargement des clients.");
        }
    }

    private void refreshTable() {
        try {
            DemoColumn.refresh(requestTable, "requests", Request::getId);
            requestTable.setItems(FXCollections.observableArrayList(service.listRequests()));
        } catch (Exception e) {
            errorLabel.setText("Erreur de chargement.");
        }
    }

    @FXML
    private void handleCreate() {
        errorLabel.setText("");

        Client selectedClient = clientCombo.getValue();
        RequestType selectedType = typeCombo.getValue();

        if (selectedClient == null || selectedType == null) {
            errorLabel.setText("Veuillez sélectionner un client et un type.");
            return;
        }

        Request r = new Request();
        r.setId(editingId);
        r.setClient(selectedClient);
        r.setType(selectedType);

        // F4: Map new fields
        try {
            r.setLoadDescription(loadDescField.getText().trim());
            if (!quantityField.getText().isBlank()) r.setQuantity(Integer.parseInt(quantityField.getText().trim()));
            if (!weightField.getText().isBlank()) r.setWeightPerItem(new java.math.BigDecimal(weightField.getText().trim().replace(',', '.')));
        } catch (NumberFormatException e) {
            errorLabel.setText("Quantité ou Poids invalide. Utilisez des nombres.");
            return;
        }

        try {
            if (editingId == 0) service.createRequest(r);
            else service.updateDraft(r);
            form.close();
            refreshTable();
        } catch (Exception e) {
            errorLabel.setText(e.getMessage());
        }
    }

    private void resetForm() {
        editingId = 0;
        clientCombo.setValue(null);
        typeCombo.setValue(null);
        loadDescField.clear();
        quantityField.clear();
        weightField.clear();
        errorLabel.setText("");
    }

    @FXML private void editRequest() {
        var selected = requestTable.getSelectionModel().getSelectedItem();
        if (selected == null) { errorLabel.setText("Sélectionnez une demande."); return; }
        if (selected.getState() != com.tms.model.RequestState.DRAFT) {
            errorLabel.setText("Seule une demande en brouillon peut être modifiée.");
            return;
        }
        refreshClientCombo();
        editingId = selected.getId();
        clientCombo.setValue(clientCombo.getItems().stream().filter(c -> c.getId() == selected.getClient().getId()).findFirst().orElse(null));
        typeCombo.setValue(selected.getType());
        loadDescField.setText(java.util.Objects.toString(selected.getLoadDescription(), ""));
        quantityField.setText(java.util.Objects.toString(selected.getQuantity(), ""));
        weightField.setText(java.util.Objects.toString(selected.getWeightPerItem(), ""));
        errorLabel.setText("");
        form.show(true);
    }

    @FXML private void deleteRequest() {
        var selected = requestTable.getSelectionModel().getSelectedItem();
        if (selected == null) { errorLabel.setText("Sélectionnez une demande."); return; }
        try {
            if (!DependencyDialog.delete(requestTable, "Demande #" + selected.getId(), com.tms.dao.DependencyDAO.Entity.REQUEST, selected.getId())) return;
            if (editingId == selected.getId()) form.close();
            errorLabel.setText("");
            refreshTable();
        } catch (Exception error) {
            errorLabel.setText(com.tms.util.UiLanguage.text(error.getMessage()));
        }
    }

    @FXML
    private void handleValidate() {
        errorLabel.setText("");
        Request selected = requestTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            errorLabel.setText("Veuillez sélectionner une demande dans le tableau.");
            return;
        }

        try {
            service.validateRequest(selected);
            refreshTable();
        } catch (Exception e) {
            errorLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void handleCancel() {
        errorLabel.setText("");
        Request selected = requestTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            errorLabel.setText("Veuillez sélectionner une demande dans le tableau.");
            return;
        }

        try {
            service.cancelRequest(selected);
            refreshTable();
        } catch (Exception e) {
            errorLabel.setText(e.getMessage());
        }
    }

    @FXML private void exportRequests() {
        ExcelExport.table(requestTable, "Demandes", "");
    }
}