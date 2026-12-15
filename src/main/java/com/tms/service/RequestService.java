package com.tms.service;

import com.tms.dao.RequestDAO;
import com.tms.model.Request;
import com.tms.model.RequestState;
import com.tms.model.Role;
import com.tms.util.Session;

import java.sql.SQLException;
import java.util.List;

public class RequestService {

    private final RequestDAO dao;

    public RequestService() { this(new RequestDAO()); }
    public RequestService(RequestDAO dao) { this.dao = dao; }

    public void createRequest(Request r) throws Exception {
        Session.requireRole(Role.ADMIN); // or COMMERCIAL
        validateDraft(r);
        r.setState(RequestState.DRAFT);
        dao.insert(r);
        AuditService.log("CREATE_REQUEST", "Request", r.getId(), null, null);
    }

    private void validateDraft(Request r) {
        if (r.getClient() == null || r.getClient().getId() <= 0 || r.getType() == null) {
            throw new IllegalArgumentException("Sélectionnez un client actif et un type de demande.");
        }
        if (r.getLoadDescription() != null && r.getLoadDescription().length() > 255) {
            throw new IllegalArgumentException("La description est limitée à 255 caractères.");
        }
        if (r.getQuantity() != null && r.getQuantity() <= 0) {
            throw new IllegalArgumentException("La quantité doit être supérieure à zéro.");
        }
        var weight = r.getWeightPerItem();
        if (weight != null && (weight.signum() <= 0 || weight.stripTrailingZeros().scale() > 2
                || weight.compareTo(new java.math.BigDecimal("99999999.99")) > 0)) {
            throw new IllegalArgumentException("Le poids doit être positif, avec deux décimales au maximum.");
        }
    }

    public void updateDraft(Request request) throws SQLException {
        Session.requireRole(Role.ADMIN);
        validateDraft(request);
        dao.updateDraft(request);
        AuditService.log("UPDATE_REQUEST", "Request", request.getId(), null, null);
    }

    public void deleteRequest(int id) throws SQLException {
        Session.requireRole(Role.ADMIN);
        dao.delete(id);
    }

    public void validateRequest(Request r) throws Exception {
        Session.requireRole(Role.ADMIN); // or COORD
        if (r.getState() != RequestState.DRAFT) {
            throw new Exception("Seule une demande en brouillon peut être validée.");
        }
        dao.updateState(r.getId(), RequestState.DRAFT, RequestState.VALIDATED);
        AuditService.log("REQUEST_STATE_CHANGE", "Request", r.getId(), "DRAFT", "VALIDATED");
    }

    public void cancelRequest(Request r) throws Exception {
        Session.requireRole(Role.ADMIN); // or COMMERCIAL
        if (r.getState() != RequestState.DRAFT && r.getState() != RequestState.VALIDATED) {
            throw new Exception("Seule une demande en brouillon ou validée peut être annulée.");
        }
        dao.updateState(r.getId(), r.getState(), RequestState.CANCELLED);
        AuditService.log("REQUEST_STATE_CHANGE", "Request", r.getId(), r.getState().name(), "CANCELLED");
    }

    public List<Request> searchRequests(RequestSearchCriteria criteria) throws SQLException {
        Session.requireAuthenticated();
        if (criteria == null) throw new IllegalArgumentException("Les critères de recherche sont obligatoires.");
        return dao.search(criteria);
    }

    public List<Request> listRequests() throws SQLException {
        Session.requireAuthenticated();
        return dao.findAll();
    }
}