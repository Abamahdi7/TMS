package com.tms.service;

import com.tms.dao.DriverDAO;
import com.tms.dao.VehicleDAO;
import com.tms.model.Driver;
import com.tms.model.Role;
import com.tms.model.Vehicle;
import com.tms.util.Session;

import java.sql.SQLException;
import java.util.List;

public class FleetService {

    private final VehicleDAO vehicleDAO = new VehicleDAO();
    private final DriverDAO driverDAO = new DriverDAO();

    // --- Vehicles ---
    public void createVehicle(Vehicle v) throws Exception {
        Session.requireRole(Role.ADMIN);
        validateVehicle(v);
        vehicleDAO.insert(v);
        AuditService.log("CREATE_VEHICLE", "Vehicle", v.getId(), null, null);
    }

    private void validateVehicle(Vehicle v) throws Exception {
        ClientService.requireLength(v.getPlate(), 20, "L’immatriculation est obligatoire (20 caractères maximum).");
        ClientService.requireLength(v.getType(), 50, "Le type de véhicule est obligatoire (50 caractères maximum).");
        ClientService.requireLength(v.getModel(), 80, "Le modèle est obligatoire (80 caractères maximum).");
        if (!java.util.Set.of("Bon état", "Excellent état", "À réviser").contains(v.getVehicleCondition() == null ? "" : v.getVehicleCondition())) {
            throw new IllegalArgumentException("Sélectionnez l’état du véhicule.");
        }
        if (!"NEW".equals(v.getPurchaseCondition()) && !"USED".equals(v.getPurchaseCondition())) {
            throw new IllegalArgumentException("Précisez si le véhicule a été acheté neuf ou d’occasion.");
        }
        if (v.getPurchaseDate() == null || v.getPurchaseDate().isAfter(java.time.LocalDate.now())) {
            throw new IllegalArgumentException("Indiquez une date d’achat valide, au plus tard aujourd’hui.");
        }
        if (v.getCapacityKg() == null || v.getCapacityKg().signum() <= 0
                || v.getCapacityKg().compareTo(new java.math.BigDecimal("99999999.99")) > 0
                || v.getCapacityKg().stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("La capacité en kg doit être positive, avec deux décimales au maximum.");
        }
        if (vehicleDAO.existsPlate(v.getPlate(), v.getId())) {
            throw new Exception("Un véhicule avec cette immatriculation existe déjà.");
        }
    }

    public void updateVehicle(Vehicle v) throws Exception {
        Session.requireRole(Role.ADMIN);
        validateVehicle(v);
        vehicleDAO.update(v);
        AuditService.log("UPDATE_VEHICLE", "Vehicle", v.getId(), null, null);
    }

    public void deleteVehicle(int id) throws SQLException {
        Session.requireRole(Role.ADMIN);
        vehicleDAO.delete(id);
    }

    public List<Vehicle> listVehicles() throws SQLException {
        Session.requireAuthenticated();
        return vehicleDAO.findAllActive();
    }

    // --- Drivers ---
    public void createDriver(Driver d) throws Exception {
        Session.requireRole(Role.ADMIN);
        validateDriver(d);
        driverDAO.insert(d);
        AuditService.log("CREATE_DRIVER", "Driver", d.getId(), null, null);
    }

    private void validateDriver(Driver d) {
        ClientService.requireLength(d.getFullName(), 100, "Le nom du chauffeur est obligatoire (100 caractères maximum).");
        ClientService.requireLength(d.getLicenseNumber(), 50, "Le numéro de permis est obligatoire (50 caractères maximum).");
        if (!ClientService.validPhone(d.getPhone())) {
            throw new IllegalArgumentException("Saisissez un numéro de téléphone valide.");
        }
        if (d.getLicenseValidUntil() == null || d.getLicenseValidUntil().isBefore(java.time.LocalDate.now())) {
            throw new IllegalArgumentException("Saisissez une date de validité du permis actuelle ou future.");
        }
    }

    public void updateDriver(Driver d) throws SQLException {
        Session.requireRole(Role.ADMIN);
        validateDriver(d);
        driverDAO.update(d);
        AuditService.log("UPDATE_DRIVER", "Driver", d.getId(), null, null);
    }

    public void deleteDriver(int id) throws SQLException {
        Session.requireRole(Role.ADMIN);
        driverDAO.delete(id);
    }

    public void assignVehicle(Driver driver, Vehicle vehicle) throws Exception {
        Session.requireRole(Role.ADMIN);
        if (driver == null) throw new IllegalArgumentException("Sélectionnez un chauffeur.");
        driverDAO.assignVehicle(driver.getId(), vehicle == null ? null : vehicle.getId());
    }

    public List<Driver> listDrivers() throws SQLException {
        Session.requireAuthenticated();
        return driverDAO.findAllActive();
    }
}