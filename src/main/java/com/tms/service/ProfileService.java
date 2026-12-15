package com.tms.service;

import com.tms.dao.UserDAO;
import com.tms.model.User;
import com.tms.util.Session;

import java.sql.SQLException;
import java.time.LocalDate;

public final class ProfileService {
    private final UserDAO users = new UserDAO();

    public User.Profile load() throws SQLException {
        Session.requireAuthenticated();
        return users.findProfile(Session.getUser().getId());
    }

    public void save(User.Profile input) throws SQLException {
        Session.requireAuthenticated();
        users.saveProfile(Session.getUser().getId(), validate(input));
    }

    static User.Profile validate(User.Profile profile) {
        String firstName = field(profile.firstName(), 100);
        String lastName = field(profile.lastName(), 100);
        String nationalId = field(profile.nationalId(), 24);
        String email = field(profile.email(), 254);
        String phone = field(profile.phone(), 30);
        LocalDate birthDate = profile.birthDate();
        if (birthDate != null && (birthDate.isAfter(LocalDate.now()) || birthDate.isBefore(LocalDate.of(1900, 1, 1)))) {
            throw new IllegalArgumentException("La date de naissance est invalide.");
        }
        if (nationalId != null && !nationalId.matches("[A-Za-z0-9][A-Za-z0-9 -]*")) {
            throw new IllegalArgumentException("Le numéro de CIN est invalide.");
        }
        if (email != null && !email.matches("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+")) {
            throw new IllegalArgumentException("Saisissez une adresse e-mail valide.");
        }
        if (phone != null && !ClientService.validPhone(phone)) {
            throw new IllegalArgumentException("Saisissez un numéro de téléphone valide.");
        }
        return new User.Profile(firstName, lastName, birthDate, nationalId, email, phone);
    }

    private static String field(String value, int limit) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.strip();
        if (trimmed.length() > limit) throw new IllegalArgumentException("Un champ dépasse la longueur autorisée.");
        return trimmed;
    }
}