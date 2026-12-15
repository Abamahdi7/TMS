package com.tms.controller;

import com.tms.model.Driver;
import com.tms.model.Vehicle;
import com.tms.service.FleetService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

import java.math.BigDecimal;

public class FleetController {

    // Vehicles UI
    @FXML private TableView<Vehicle> vehicleTable;
    @FXML private TableColumn<Vehicle, String> colPlate, colVType;
    @FXML private TableColumn<Vehicle, BigDecimal> colCapKg;
    @FXML private TextField plateField, vTypeField, capKgField;
    @FXML private Label vErrorLabel;

    // Drivers UI
    @FXML private TableView<Driver> driverTable;
    @FXML private TableColumn<Driver, String> colDName, colDPhone, colLicense;
    @FXML private TableColumn<Driver, String> colValidUntil; // Display as string for simplicity
    @FXML private TextField dNameField, dPhoneField, licenseField;
    @FXML private DatePicker validUntilPicker;
    @FXML private Label dErrorLabel;

    @FXML private TextField modelField;
    @FXML private ComboBox<String> conditionField, purchaseField, vehicleSort, driverSort;
    @FXML private DatePicker purchaseDate;
    @FXML private TableColumn<Vehicle, String> colModel, colCondition, colPurchase;
    @FXML private TableColumn<Vehicle, java.time.LocalDate> colPurchaseDate;
    @FXML private TableColumn<Driver, String> colAssignment;
    @FXML private ComboBox<Vehicle> assignedVehicle;

    @FXML private Label vehicleTitle, driverTitle;
    @FXML private Button vehicleSave, driverSave;
    private InlineForm vehicleForm, driverForm;
    private int editingVehicle, editingDriver;

    private final FleetService service = new FleetService();

    @FXML
    public void initialize() {
        vehicleForm = new InlineForm((javafx.scene.layout.VBox) vehicleTitle.getParent(), vehicleTitle, vehicleSave, this::resetVehicle);
        driverForm = new InlineForm((javafx.scene.layout.VBox) driverTitle.getParent(), driverTitle, driverSave, this::resetDriver);
        conditionField.getItems().setAll("Excellent état", "Bon état", "À réviser");
        purchaseField.getItems().setAll("Neuf", "Occasion");
        for (ComboBox<String> sort : java.util.List.of(vehicleSort, driverSort)) {
            sort.getItems().setAll("Ajouts les plus récents", "Ajouts les plus anciens", "Ordre alphabétique");
            sort.getSelectionModel().selectFirst();
            sort.setOnAction(event -> sortTables());
        }
        vErrorLabel.visibleProperty().bind(vErrorLabel.textProperty().isNotEmpty());
        dErrorLabel.visibleProperty().bind(dErrorLabel.textProperty().isNotEmpty());
        colModel.setCellValueFactory(new PropertyValueFactory<>("model"));
        colCondition.setCellValueFactory(new PropertyValueFactory<>("vehicleCondition"));
        colPurchaseDate.setCellValueFactory(new PropertyValueFactory<>("purchaseDate"));
        colPurchase.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                switch (java.util.Objects.toString(cell.getValue().getPurchaseCondition(), "")) {
                    case "NEW" -> "Neuf";
                    case "USED" -> "Occasion";
                    default -> "—";
                }));
        colAssignment.setCellValueFactory(new PropertyValueFactory<>("vehiclePlate"));
        assignedVehicle.setConverter(new javafx.util.StringConverter<>() {
            public String toString(Vehicle vehicle) { return vehicle == null ? "" : vehicle.getPlate(); }
            public Vehicle fromString(String value) { return null; }
        });
        driverTable.getSelectionModel().selectedItemProperty().addListener((o, previous, driver) ->
                assignedVehicle.setValue(driver == null ? null : assignedVehicle.getItems().stream()
                        .filter(vehicle -> java.util.Objects.equals(driver.getVehicleId(), vehicle.getId()))
                        .findFirst().orElse(null)));

        // Setup Vehicle Table
        colPlate.setCellValueFactory(new PropertyValueFactory<>("plate"));
        colVType.setCellValueFactory(new PropertyValueFactory<>("type"));
        colCapKg.setCellValueFactory(new PropertyValueFactory<>("capacityKg"));

        // Setup Driver Table
        colDName.setCellValueFactory(new PropertyValueFactory<>("fullName"));
        colDPhone.setCellValueFactory(new PropertyValueFactory<>("phone"));
        colLicense.setCellValueFactory(new PropertyValueFactory<>("licenseNumber"));
        colValidUntil.setCellValueFactory(cellData -> {
            if (cellData.getValue().getLicenseValidUntil() != null) {
                return new javafx.beans.property.SimpleStringProperty(cellData.getValue().getLicenseValidUntil().toString());
            }
            return new javafx.beans.property.SimpleStringProperty("Inconnu");
        });

        refreshTables();
    }

    private void refreshTables() {
        try {
            DemoColumn.refresh(vehicleTable, "vehicles", Vehicle::getId);
            vehicleTable.setItems(FXCollections.observableArrayList(service.listVehicles()));
            DemoColumn.refresh(driverTable, "drivers", Driver::getId);
            driverTable.setItems(FXCollections.observableArrayList(service.listDrivers()));
            assignedVehicle.getItems().setAll(vehicleTable.getItems());
            sortTables();
        } catch (Exception e) {
            vErrorLabel.setText("Erreur de chargement.");
        }
    }

    private void sortTables() {
        vehicleTable.getSortOrder().clear();
        driverTable.getSortOrder().clear();
        vehicleTable.getItems().sort(fleetOrder(vehicleSort.getSelectionModel().getSelectedIndex(),
                Vehicle::getId, Vehicle::getPlate));
        driverTable.getItems().sort(fleetOrder(driverSort.getSelectionModel().getSelectedIndex(),
                Driver::getId, Driver::getFullName));
    }

    private <T> java.util.Comparator<T> fleetOrder(int order, java.util.function.ToIntFunction<T> id,
                                                   java.util.function.Function<T, String> name) {
        var byId = java.util.Comparator.comparingInt(id);
        return switch (order) {
            case 1 -> byId;
            case 2 -> java.util.Comparator.comparing(name, String.CASE_INSENSITIVE_ORDER);
            default -> byId.reversed();
        };
    }

    @FXML
    private void assignVehicle() {
        if (assignedVehicle.getValue() == null) {
            dErrorLabel.setText(com.tms.util.UiLanguage.text("Choisir un véhicule"));
            return;
        }
        saveAssignment(assignedVehicle.getValue());
    }

    @FXML
    private void removeAssignment() {
        saveAssignment(null);
    }

    private void saveAssignment(Vehicle vehicle) {
        dErrorLabel.setText("");
        try {
            service.assignVehicle(driverTable.getSelectionModel().getSelectedItem(), vehicle);
            refreshTables();
        } catch (Exception e) {
            dErrorLabel.setText(e.getMessage());
        }
    }

    private void resetVehicle() {
        editingVehicle = 0;
        plateField.clear();
        vTypeField.clear();
        capKgField.clear();
        modelField.clear();
        conditionField.setValue(null);
        purchaseField.setValue(null);
        purchaseDate.setValue(null);
        vErrorLabel.setText("");
    }

    private void resetDriver() {
        editingDriver = 0;
        dNameField.clear();
        dPhoneField.clear();
        licenseField.clear();
        validUntilPicker.setValue(null);
        dErrorLabel.setText("");
    }

    @FXML private void editVehicle() {
        var vehicle = vehicleTable.getSelectionModel().getSelectedItem();
        if (vehicle == null) { vErrorLabel.setText("Sélectionnez un véhicule."); return; }
        editingVehicle = vehicle.getId();
        plateField.setText(vehicle.getPlate());
        vTypeField.setText(java.util.Objects.toString(vehicle.getType(), ""));
        modelField.setText(java.util.Objects.toString(vehicle.getModel(), ""));
        conditionField.setValue(vehicle.getVehicleCondition());
        purchaseField.setValue(vehicle.getPurchaseCondition() == null ? null : "NEW".equals(vehicle.getPurchaseCondition()) ? "Neuf" : "Occasion");
        purchaseDate.setValue(vehicle.getPurchaseDate());
        capKgField.setText(vehicle.getCapacityKg() == null ? "" : vehicle.getCapacityKg().toPlainString());
        vErrorLabel.setText("");
        vehicleForm.show(true);
    }

    @FXML private void deleteVehicle() {
        var vehicle = vehicleTable.getSelectionModel().getSelectedItem();
        if (vehicle == null) { vErrorLabel.setText("Sélectionnez un véhicule."); return; }
        try {
            if (!DependencyDialog.delete(vehicleTable, vehicle.getPlate(), com.tms.dao.DependencyDAO.Entity.VEHICLE, vehicle.getId())) return;
            if (editingVehicle == vehicle.getId()) vehicleForm.close();
            vErrorLabel.setText("");
            refreshTables();
        } catch (Exception error) {
            vErrorLabel.setText(com.tms.util.UiLanguage.text(error.getMessage()));
        }
    }

    @FXML private void editDriver() {
        var driver = driverTable.getSelectionModel().getSelectedItem();
        if (driver == null) { dErrorLabel.setText("Sélectionnez un chauffeur."); return; }
        editingDriver = driver.getId();
        dNameField.setText(driver.getFullName());
        dPhoneField.setText(java.util.Objects.toString(driver.getPhone(), ""));
        licenseField.setText(java.util.Objects.toString(driver.getLicenseNumber(), ""));
        validUntilPicker.setValue(driver.getLicenseValidUntil());
        dErrorLabel.setText("");
        driverForm.show(true);
    }

    @FXML private void deleteDriver() {
        var driver = driverTable.getSelectionModel().getSelectedItem();
        if (driver == null) { dErrorLabel.setText("Sélectionnez un chauffeur."); return; }
        try {
            if (!DependencyDialog.delete(driverTable, driver.getFullName(), com.tms.dao.DependencyDAO.Entity.DRIVER, driver.getId())) return;
            if (editingDriver == driver.getId()) driverForm.close();
            dErrorLabel.setText("");
            refreshTables();
        } catch (Exception error) {
            dErrorLabel.setText(com.tms.util.UiLanguage.text(error.getMessage()));
        }
    }

    @FXML
    private void handleSaveVehicle() {
        vErrorLabel.setText("");
        if (plateField.getText().isBlank()) {
            vErrorLabel.setText("L'immatriculation est obligatoire.");
            return;
        }

        Vehicle v = new Vehicle();
        v.setId(editingVehicle);
        v.setPlate(plateField.getText().trim());
        v.setType(vTypeField.getText().trim());
        v.setModel(modelField.getText().trim());
        v.setVehicleCondition(conditionField.getValue());
        String purchase = purchaseField.getValue();
        v.setPurchaseCondition(purchase == null ? null : "Neuf".equals(purchase) ? "NEW" : "USED");
        v.setPurchaseDate(purchaseDate.getValue());

        try {
            if (!capKgField.getText().isBlank()) {
                v.setCapacityKg(new BigDecimal(capKgField.getText().trim().replace(',', '.')));
            }
            if (editingVehicle == 0) service.createVehicle(v);
            else service.updateVehicle(v);
            vehicleForm.close();
            refreshTables();
        } catch (NumberFormatException e) {
            vErrorLabel.setText("La capacité doit être un nombre valide.");
        } catch (Exception e) {
            vErrorLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void handleSaveDriver() {
        dErrorLabel.setText("");
        if (dNameField.getText().isBlank()) {
            dErrorLabel.setText("Le nom est obligatoire.");
            return;
        }

        Driver d = new Driver();
        d.setId(editingDriver);
        d.setFullName(dNameField.getText().trim());
        d.setPhone(dPhoneField.getText().trim());
        d.setLicenseNumber(licenseField.getText().trim());
        d.setLicenseValidUntil(validUntilPicker.getValue());

        try {
            if (editingDriver == 0) service.createDriver(d);
            else service.updateDriver(d);
            driverForm.close();
            refreshTables();
        } catch (Exception e) {
            dErrorLabel.setText(e.getMessage());
        }
    }

    @FXML private void exportVehicles() {
        ExcelExport.table(vehicleTable, "Véhicules", "");
    }

    @FXML private void exportDrivers() {
        ExcelExport.table(driverTable, "Chauffeurs", "");
    }
}