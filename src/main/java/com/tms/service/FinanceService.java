package com.tms.service;

import com.tms.dao.FinanceDAO;
import com.tms.model.*;
import com.tms.util.Session;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

public class FinanceService {

    private final FinanceDAO financeDAO = new FinanceDAO();

    // Le commercial peut annoncer, mais seul le financier confirme.
    public void announcePayment(Request request, BigDecimal amount) throws Exception {
        Session.requireRole(Role.ADMIN); // ou COMMERCIAL
        validateAmount(amount);
        Payment p = new Payment();
        p.setRequest(request);
        p.setAmount(amount);
        p.setState(PaymentState.ANNOUNCED);
        financeDAO.insertPayment(p);
    }

    public void confirmPayment(Payment p) throws Exception {
        // Autorisation stricte au point d'exécution
        Session.requireRole(Role.FINANCIER);
        if (p.getState() != PaymentState.ANNOUNCED && p.getState() != PaymentState.PENDING) {
            throw new Exception("Seul un paiement annoncé ou en attente peut être confirmé.");
        }
        financeDAO.updatePaymentState(p.getId(), p.getState(), PaymentState.CONFIRMED);

        AuditService.log("PAYMENT_CONFIRM", "Payment", p.getId(), p.getState().name(), PaymentState.CONFIRMED.name()); // logs
    }

    public void rejectPayment(Payment p) throws Exception {
        Session.requireRole(Role.FINANCIER);
        if (p.getState() != PaymentState.ANNOUNCED && p.getState() != PaymentState.PENDING) {
            throw new IllegalArgumentException("Seul un paiement annoncé ou en attente peut être rejeté.");
        }
        financeDAO.updatePaymentState(p.getId(), p.getState(), PaymentState.REJECTED);

        AuditService.log("PAYMENT_REJECT", "Payment", p.getId(), p.getState().name(), PaymentState.REJECTED.name()); // logs
    }

    public void addExpense(Mission mission, String category, BigDecimal amount, java.time.LocalDate date, String ref) throws Exception {
        saveExpense(0, mission, category, amount, date, ref);
    }

    public void saveExpense(int id, Mission mission, String category, BigDecimal amount, java.time.LocalDate date, String ref) throws Exception {
        Session.requireRole(Role.FINANCIER);
        if (mission == null || mission.getId() <= 0 || date == null) {
            throw new IllegalArgumentException("La mission et la date sont obligatoires.");
        }
        ClientService.requireLength(category, 50, "La catégorie est obligatoire (50 caractères maximum).");
        if (ref != null && ref.length() > 100) throw new IllegalArgumentException("La référence est limitée à 100 caractères.");
        validateAmount(amount);
        Expense e = new Expense();
        e.setMission(mission);
        e.setCategory(category);
        e.setAmount(amount);
        e.setExpenseDate(date);
        e.setReference(ref);
        if (id == 0) {
            financeDAO.insertExpense(e);
            AuditService.log("ADD_EXPENSE", "Expense", e.getId(), null, e.getAmount().toString());
        } else {
            e.setId(id);
            financeDAO.updateExpense(e);
            AuditService.log("UPDATE_EXPENSE", "Expense", id, null, amount.toPlainString());
        }
    }

    public void deleteExpense(int id) throws SQLException {
        Session.requireRole(Role.FINANCIER);
        financeDAO.deleteExpense(id);
        AuditService.log("DELETE_EXPENSE", "Expense", id, null, null);
    }

    public void changePaymentAmount(int id, BigDecimal amount) throws SQLException {
        Session.requireRole(Role.FINANCIER);
        validateAmount(amount);
        financeDAO.updatePaymentAmount(id, amount);
        AuditService.log("UPDATE_PAYMENT", "Payment", id, null, amount.toPlainString());
    }

    public void deletePayment(int id) throws SQLException {
        Session.requireRole(Role.FINANCIER);
        financeDAO.deletePayment(id);
        AuditService.log("DELETE_PAYMENT", "Payment", id, null, null);
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2
                || amount.compareTo(new BigDecimal("9999999999.99")) > 0) {
            throw new IllegalArgumentException("Le montant doit être positif, avec deux décimales au maximum.");
        }
    }

    public List<Payment> listPayments() throws SQLException {
        Session.requireAuthenticated();
        return financeDAO.findAllPayments();
    }

    public List<Expense> listExpenses() throws SQLException {
        Session.requireAuthenticated();
        return financeDAO.findAllExpenses();
    }
}