package com.tms.controller;

import com.tms.model.Client;
import com.tms.service.ClientService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ClientController {
    @FXML private TableView<Client> clientTable;
    @FXML private TableColumn<Client, String> colName, colPhone, colEmail, colTaxId, colCreated, colEnded, colStatus;
    @FXML private TextField nameField, phoneField, emailField, taxIdField;
    @FXML private ComboBox<String> addressField;
    @FXML private Label errorLabel;
    @FXML private Label clientTitle;
    @FXML private Button clientSave;
    private InlineForm form;
    private int editingId;

    private final ClientService service = new ClientService();

    @FXML
    public void initialize() {
        colName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colPhone.setCellValueFactory(new PropertyValueFactory<>("phone"));
        colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        colTaxId.setCellValueFactory(new PropertyValueFactory<>("taxId"));
        colCreated.setCellValueFactory(cell -> new SimpleStringProperty(date(cell.getValue().getCreatedAt())));
        colEnded.setCellValueFactory(cell -> new SimpleStringProperty(date(cell.getValue().getEndedAt())));
        colStatus.setCellValueFactory(cell -> com.tms.util.UiLanguage.binding(cell.getValue().isArchived() ? "Archivé" : "Actif"));
        form = new InlineForm((javafx.scene.layout.VBox) clientTitle.getParent(), clientTitle, clientSave, this::resetForm);
        for (TextField field : new TextField[]{nameField, phoneField, emailField, taxIdField}) {
            field.setOnAction(event -> handleSave());
        }
        refreshTable();
    }

    private String date(LocalDateTime date) {
        return date == null ? "—" : date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    private void refreshTable() {
        try {
            var clients = service.listAllClients();
            DemoColumn.refresh(clientTable, "clients", Client::getId);
            clientTable.setItems(FXCollections.observableArrayList(clients));
            addressField.getItems().setAll(clients.stream().map(Client::getAddress)
                    .filter(address -> address != null && !address.isBlank()).distinct().sorted().toList());
        } catch (Exception e) {
            errorLabel.setText("Impossible de charger les clients. Vérifiez la connexion et la migration MySQL.");
        }
    }

    @FXML
    private void handleSave() {
        errorLabel.setText("");
        if (!form.isOpen()) return;
        Client client = new Client();
        client.setId(editingId);
        client.setName(nameField.getText().trim());
        client.setPhone(phoneField.getText().trim());
        client.setEmail(emailField.getText().trim());
        client.setTaxId(taxIdField.getText().trim());
        client.setAddress(addressField.getEditor().getText().trim());
        try {
            if (editingId == 0) service.createClient(client);
            else service.updateClient(client);
            form.close();
            refreshTable();
        } catch (Exception e) {
            errorLabel.setText(com.tms.util.UiLanguage.text(e.getMessage()));
        }
    }

    private void resetForm() {
        editingId = 0;
        nameField.clear();
        phoneField.clear();
        emailField.clear();
        taxIdField.clear();
        addressField.setValue(null);
        addressField.getEditor().clear();
        errorLabel.setText("");
    }

    @FXML private void editClient() {
        Client client = selectedClient();
        if (client == null) return;
        editingId = client.getId();
        nameField.setText(java.util.Objects.toString(client.getName(), ""));
        phoneField.setText(java.util.Objects.toString(client.getPhone(), ""));
        emailField.setText(java.util.Objects.toString(client.getEmail(), ""));
        taxIdField.setText(java.util.Objects.toString(client.getTaxId(), ""));
        addressField.setValue(client.getAddress());
        addressField.getEditor().setText(java.util.Objects.toString(client.getAddress(), ""));
        form.show(true);
    }

    @FXML private void deleteClient() {
        Client client = selectedClient();
        if (client == null) return;
        try {
            if (!DependencyDialog.delete(clientTable, client.getName(), com.tms.dao.DependencyDAO.Entity.CLIENT, client.getId())) return;
            if (editingId == client.getId()) form.close();
            refreshTable();
        } catch (Exception error) {
            errorLabel.setText(com.tms.util.UiLanguage.text(error.getMessage()));
        }
    }

    @FXML
    private void toggleArchive() {
        Client client = selectedClient();
        if (client == null) return;
        boolean archive = !client.isArchived();
        ButtonType confirm = new ButtonType(com.tms.util.UiLanguage.text("Confirmer"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(com.tms.util.UiLanguage.text("Annuler"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION,
                com.tms.util.UiLanguage.text(archive ? "Archiver ce client et terminer sa période active ?" : "Réactiver ce client et ouvrir une nouvelle période ?"),
                confirm, cancel);
        dialog.initOwner(clientTable.getScene().getWindow());
        dialog.setTitle(com.tms.util.UiLanguage.text(archive ? "Archiver le client" : "Réactiver le client"));
        dialog.setHeaderText(client.getName());
        if (dialog.showAndWait().orElse(cancel) != confirm) return;
        try {
            service.setArchived(client, archive);
            refreshTable();
        } catch (Exception e) {
            errorLabel.setText(com.tms.util.UiLanguage.text(e.getMessage()));
        }
    }

    private Client selectedClient() {
        errorLabel.setText("");
        Client client = clientTable.getSelectionModel().getSelectedItem();
        if (client == null) errorLabel.setText(com.tms.util.UiLanguage.text("Sélectionnez un client dans le tableau."));
        return client;
    }

    @FXML private void exportClients() {
        ExcelExport.table(clientTable, "Clients", "");
    }
}