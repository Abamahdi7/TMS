package com.tms.controller;

import com.tms.model.*;
import com.tms.service.FinanceService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

import java.math.BigDecimal;
import java.time.LocalDate;

public class FinanceController {

    @FXML private TableView<Payment> paymentTable;
    @FXML private TableColumn<Payment, Integer> colPayId;
    @FXML private TableColumn<Payment, String> colPayReq, colPayClient, colPayAmount, colPayState;
    @FXML private Label payErrorLabel;

    @FXML private TableView<Expense> expenseTable;
    @FXML private TableColumn<Expense, Integer> colExpId;
    @FXML private TableColumn<Expense, String> colExpMission, colExpCat, colExpAmount, colExpDate;
    @FXML private TextField expMissionField, expCatField, expAmountField, expRefField;
    @FXML private DatePicker expDatePicker;
    @FXML private Label expErrorLabel;

    @FXML private Label expenseTitle;
    @FXML private Button expenseSave;
    private InlineForm form;
    private int editingId;

    private final FinanceService service = new FinanceService();

    @FXML
    public void initialize() {
        form = new InlineForm((javafx.scene.layout.VBox) expenseTitle.getParent(), expenseTitle, expenseSave, this::resetForm);
        // Payments Table
        colPayId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colPayReq.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(String.valueOf(c.getValue().getRequest().getId())));
        colPayClient.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getRequest().getClient().getName()));
        colPayAmount.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getAmount().toString()));
        colPayState.setCellValueFactory(c -> com.tms.util.UiLanguage.binding(c.getValue().getState().getLabel()));

        // Expenses Table
        colExpId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colExpMission.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(String.valueOf(c.getValue().getMission().getId())));
        colExpCat.setCellValueFactory(new PropertyValueFactory<>("category"));
        colExpAmount.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getAmount().toString()));
        colExpDate.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getExpenseDate().toString()));

        refreshData();
    }

    public void refreshData() {
        try {
            DemoColumn.refresh(paymentTable, "payments", Payment::getId);
            paymentTable.setItems(FXCollections.observableArrayList(service.listPayments()));
            DemoColumn.refresh(expenseTable, "expenses", Expense::getId);
            expenseTable.setItems(FXCollections.observableArrayList(service.listExpenses()));
        } catch (Exception e) {
            payErrorLabel.setText("Erreur de chargement.");
        }
    }

    @FXML
    private void handleConfirm() {
        payErrorLabel.setText("");
        Payment selected = paymentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            payErrorLabel.setText("Sélectionnez un paiement.");
            return;
        }
        try {
            service.confirmPayment(selected);
            refreshData();
        } catch (Exception e) {
            payErrorLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void handleReject() {
        payErrorLabel.setText("");
        Payment selected = paymentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            payErrorLabel.setText("Sélectionnez un paiement.");
            return;
        }
        try {
            service.rejectPayment(selected);
            refreshData();
        } catch (Exception e) {
            payErrorLabel.setText(e.getMessage());
        }
    }

    private void resetForm() {
        editingId = 0;
        expMissionField.clear();
        expCatField.clear();
        expAmountField.clear();
        expRefField.clear();
        expDatePicker.setValue(null);
        expErrorLabel.setText("");
    }

    @FXML private void editExpense() {
        Expense selected = expenseTable.getSelectionModel().getSelectedItem();
        if (selected == null) { expErrorLabel.setText("Sélectionnez une dépense."); return; }
        editingId = selected.getId();
        expMissionField.setText(Integer.toString(selected.getMission().getId()));
        expCatField.setText(selected.getCategory());
        expAmountField.setText(selected.getAmount().toPlainString());
        expRefField.setText(java.util.Objects.toString(selected.getReference(), ""));
        expDatePicker.setValue(selected.getExpenseDate());
        expErrorLabel.setText("");
        form.show(true);
    }

    @FXML private void deleteExpense() {
        Expense selected = expenseTable.getSelectionModel().getSelectedItem();
        if (selected == null) { expErrorLabel.setText("Sélectionnez une dépense."); return; }
        try {
            if (com.tms.util.Session.isLoggedIn() && com.tms.util.Session.getUser().hasRole(Role.ADMIN)) {
                if (!DependencyDialog.delete(expenseTable, "Dépense #" + selected.getId(),
                        com.tms.dao.DependencyDAO.Entity.EXPENSE, selected.getId())) return;
            } else {
                if (!InlineForm.confirmDeletion(expenseTable, "Dépense #" + selected.getId())) return;
                service.deleteExpense(selected.getId());
            }
            if (editingId == selected.getId()) form.close();
            expErrorLabel.setText("");
            refreshData();
        } catch (Exception error) {
            expErrorLabel.setText(error.getMessage());
        }
    }

    @FXML private void editPayment() {
        Payment selected = paymentTable.getSelectionModel().getSelectedItem();
        if (selected == null) { payErrorLabel.setText("Sélectionnez un paiement."); return; }
        if (selected.getState() != PaymentState.ANNOUNCED && selected.getState() != PaymentState.PENDING) {
            payErrorLabel.setText("Seul un paiement annoncé ou en attente peut être modifié.");
            return;
        }
        TextInputDialog dialog = new TextInputDialog(selected.getAmount().toPlainString());
        dialog.initOwner(paymentTable.getScene().getWindow());
        dialog.setTitle(com.tms.util.UiLanguage.text("Modifier"));
        dialog.setHeaderText("Paiement #" + selected.getId());
        dialog.setContentText(com.tms.util.UiLanguage.text("Montant (MAD)"));
        dialog.showAndWait().ifPresent(value -> {
            try {
                service.changePaymentAmount(selected.getId(), new BigDecimal(value.strip().replace(',', '.')));
                payErrorLabel.setText("");
                refreshData();
            } catch (NumberFormatException invalid) {
                payErrorLabel.setText("Montant invalide.");
            } catch (Exception error) {
                payErrorLabel.setText(error.getMessage());
            }
        });
    }

    @FXML private void deletePayment() {
        Payment selected = paymentTable.getSelectionModel().getSelectedItem();
        if (selected == null) { payErrorLabel.setText("Sélectionnez un paiement."); return; }
        try {
            if (com.tms.util.Session.isLoggedIn() && com.tms.util.Session.getUser().hasRole(Role.ADMIN)) {
                if (!DependencyDialog.delete(paymentTable, "Paiement #" + selected.getId(),
                        com.tms.dao.DependencyDAO.Entity.PAYMENT, selected.getId())) return;
            } else {
                if (!InlineForm.confirmDeletion(paymentTable, "Paiement #" + selected.getId())) return;
                service.deletePayment(selected.getId());
            }
            payErrorLabel.setText("");
            refreshData();
        } catch (Exception error) {
            payErrorLabel.setText(error.getMessage());
        }
    }

    @FXML
    private void handleAddExpense() {
        expErrorLabel.setText("");
        try {
            int missionId = Integer.parseInt(expMissionField.getText().trim());
            String cat = expCatField.getText().trim();
            BigDecimal amount = new BigDecimal(expAmountField.getText().trim().replace(',', '.'));
            LocalDate date = expDatePicker.getValue();
            String ref = expRefField.getText().trim();

            if (date == null) throw new Exception("La date est obligatoire.");

            Mission m = new Mission();
            m.setId(missionId);

            service.saveExpense(editingId, m, cat, amount, date, ref);
            form.close();
            refreshData();
        } catch (NumberFormatException e) {
            expErrorLabel.setText("ID Mission ou Montant invalide.");
        } catch (Exception e) {
            expErrorLabel.setText(e.getMessage());
        }
    }

    @FXML private void exportPayments() {
        ExcelExport.table(paymentTable, "Paiements", "");
    }

    @FXML private void exportExpenses() {
        ExcelExport.table(expenseTable, "Dépenses", "");
    }

    @FXML private void announcePayment() {
        try {
            com.tms.util.Session.requireRole(Role.ADMIN);
            var choices = new java.util.LinkedHashMap<String, Request>();
            for (Request request : new com.tms.service.RequestService().listRequests()) {
                if (request.getState() == RequestState.VALIDATED || request.getState() == RequestState.CLOSED) {
                    choices.put("#" + request.getId() + " — " + request.getClient().getName(), request);
                }
            }
            if (choices.isEmpty()) {
                payErrorLabel.setText(com.tms.util.UiLanguage.text("Sélectionnez une demande validée ou clôturée."));
                return;
            }
            var pick = new ChoiceDialog<String>(null, choices.keySet());
            pick.initOwner(paymentTable.getScene().getWindow());
            pick.setTitle(com.tms.util.UiLanguage.text("Annoncer un paiement"));
            pick.setHeaderText(com.tms.util.UiLanguage.text("Sélectionnez une demande validée ou clôturée."));
            var selected = pick.showAndWait();
            if (selected.isEmpty()) return;
            var amount = new TextInputDialog();
            amount.initOwner(paymentTable.getScene().getWindow());
            amount.setTitle(com.tms.util.UiLanguage.text("Annoncer un paiement"));
            amount.setHeaderText(selected.get());
            amount.setContentText(com.tms.util.UiLanguage.text("Montant (MAD)"));
            var entered = amount.showAndWait();
            if (entered.isEmpty()) return;
            service.announcePayment(choices.get(selected.get()), new BigDecimal(entered.get().strip().replace(',', '.')));
            payErrorLabel.setText("");
            refreshData();
        } catch (NumberFormatException error) {
            payErrorLabel.setText(com.tms.util.UiLanguage.text("Montant invalide."));
        } catch (Exception error) {
            payErrorLabel.setText(com.tms.util.UiLanguage.text(error.getMessage()));
        }
    }
}