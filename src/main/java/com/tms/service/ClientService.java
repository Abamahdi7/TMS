package com.tms.service;

import com.tms.dao.ClientDAO;
import com.tms.model.Client;
import com.tms.model.Role;
import com.tms.util.Session;

import java.sql.SQLException;
import java.util.List;

public class ClientService {

    private final ClientDAO dao = new ClientDAO();

    public void createClient(Client c) throws Exception {
        Session.requireRole(Role.ADMIN); // Or Role.COMMERCIAL if allowed
        validateIdentity(c);
        dao.insert(c);
        AuditService.log("CREATE_CLIENT", "Client", c.getId(), null, null);
    }

    private void validateIdentity(Client c) throws Exception {
        validateClient(c);
        if (dao.hasDuplicateTaxId(c.getTaxId(), c.getId())) {
            throw new Exception("Ce numéro fiscal existe déjà. Réactivez le client si nécessaire.");
        }
        if (dao.hasMatchingContact(c)) {
            throw new IllegalArgumentException("Ce client existe déjà. Réactivez sa fiche si nécessaire.");
        }
    }

    static void validateClient(Client c) {
        requireLength(c.getName(), 100, "Le nom du client est obligatoire (100 caractères maximum).");
        String phone = c.getPhone() == null ? "" : c.getPhone();
        String email = c.getEmail() == null ? "" : c.getEmail();
        if (phone.isBlank() && email.isBlank()) {
            throw new IllegalArgumentException("Saisissez un téléphone ou une adresse e-mail.");
        }
        if (!phone.isBlank() && !validPhone(phone)) {
            throw new IllegalArgumentException("Saisissez un numéro de téléphone valide.");
        }
        if (!email.isBlank() && (email.length() > 100 || !email.matches("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+"))) {
            throw new IllegalArgumentException("Saisissez une adresse e-mail valide.");
        }
        if (c.getTaxId() != null && c.getTaxId().length() > 50) {
            throw new IllegalArgumentException("Le numéro fiscal est limité à 50 caractères.");
        }
        validateAddress(c.getAddress());
    }

    static boolean validPhone(String phone) {
        return phone != null && phone.length() <= 30 && phone.matches("\\+?[0-9() .-]+")
                && phone.replaceAll("[^0-9]", "").matches("[0-9]{7,15}");
    }

    static void requireLength(String value, int max, String message) {
        if (value == null || value.isBlank() || value.length() > max) {
            throw new IllegalArgumentException(message);
        }
    }

    private static void validateAddress(String address) {
        if (address != null && address.length() > 255) {
            throw new IllegalArgumentException("L’adresse est limitée à 255 caractères.");
        }
    }

    public List<Client> listAllClients() throws SQLException {
        Session.requireAuthenticated();
        return dao.findClients(true);
    }

    public void changeAddress(Client client, String address) throws Exception {
        Session.requireRole(Role.ADMIN);
        validateAddress(address);
        dao.updateAddress(client.getId(), address);
    }

    public void setArchived(Client client, boolean archived) throws Exception {
        Session.requireRole(Role.ADMIN);
        dao.setArchived(client.getId(), archived);
        AuditService.log(archived ? "ARCHIVE_CLIENT" : "REACTIVATE_CLIENT", "Client", client.getId(), null, null);
    }

    public void updateClient(Client c) throws Exception {
        Session.requireRole(Role.ADMIN);
        validateIdentity(c);
        dao.update(c);
        AuditService.log("UPDATE_CLIENT", "Client", c.getId(), null, null);
    }

    public void deleteClient(int id) throws SQLException {
        Session.requireRole(Role.ADMIN);
        dao.delete(id);
    }

    public List<Client> listClients() throws SQLException {
        // Everyone logged in can view clients
        Session.requireAuthenticated();
        return dao.findAllActive();
    }
}