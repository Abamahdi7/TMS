package com.tms.service;

import com.tms.dao.MissionDAO;
import com.tms.dao.RequestDAO;
import com.tms.model.*;
import com.tms.util.Session;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

public class PlanningService {

    private final MissionDAO missionDAO;
    private final RequestDAO requestDAO;

    public PlanningService() { this(new MissionDAO(), new RequestDAO()); }
    public PlanningService(MissionDAO m, RequestDAO r) { this.missionDAO = m; this.requestDAO = r; }

    public void planMission(Request request, Vehicle vehicle, Driver driver, java.time.LocalDateTime start, java.time.LocalDateTime end) throws Exception {
        savePlan(0, request, vehicle, driver, start, end);
    }

    public void updatePlan(int missionId, Request request, Vehicle vehicle, Driver driver,
                           java.time.LocalDateTime start, java.time.LocalDateTime end) throws Exception {
        savePlan(missionId, request, vehicle, driver, start, end);
    }

    public void deleteMission(int id) throws SQLException {
        Session.requireRole(Role.ADMIN);
        missionDAO.delete(id);
        AuditService.log("DELETE_MISSION", "Mission", id, null, null);
    }

    private void savePlan(int missionId, Request request, Vehicle vehicle, Driver driver,
                          java.time.LocalDateTime start, java.time.LocalDateTime end) throws Exception {
        Session.requireRole(Role.ADMIN);
        if (request == null || vehicle == null || driver == null) {
            throw new IllegalArgumentException("Sélectionnez une demande, un véhicule et un chauffeur.");
        }
        if (request.getState() != RequestState.VALIDATED) {
            throw new Exception("Seule une demande validée peut être planifiée.");
        }
        if (start == null || end == null) {
            throw new Exception("Les dates de début et de fin sont obligatoires.");
        }
        if (end.isBefore(start) || end.isEqual(start)) {
            throw new Exception("La date de fin doit être après la date de début.");
        }

        // Qualification rule: Driver license must be valid at the mission date
        if (driver.getLicenseValidUntil() != null && driver.getLicenseValidUntil().isBefore(end.toLocalDate())) {
            throw new Exception("Le permis du chauffeur n'est pas valide à cette date.");
        }

        if (driver.getVehicleId() != null && driver.getVehicleId() != vehicle.getId()) {
            throw new IllegalArgumentException("Ce chauffeur est affecté à un autre véhicule.");
        }
        if (request.getTotalWeight() != null && vehicle.getCapacityKg() != null
                && request.getTotalWeight().compareTo(vehicle.getCapacityKg()) > 0) {
            throw new IllegalArgumentException("Le poids du chargement dépasse la capacité du véhicule.");
        }

        // Conflict rule
        Timestamp sqlStart = Timestamp.valueOf(start);
        Timestamp sqlEnd = Timestamp.valueOf(end);
        if (missionId == 0 && missionDAO.hasConflict(vehicle.getId(), driver.getId(), sqlStart, sqlEnd)) {
            throw new Exception("Conflit : Le véhicule ou le chauffeur est déjà occupé sur ce créneau.");
        }

        // If all passes, create the mission
        Mission m = new Mission();
        m.setRequest(request);
        m.setVehicle(vehicle);
        m.setDriver(driver);
        m.setState(MissionState.PLANNED);
        m.setPlannedStart(start);
        m.setPlannedEnd(end);

        if (missionId == 0) {
            missionDAO.insert(m);
            AuditService.log("CREATE_MISSION", "Mission", m.getId(), null, "State: PLANNED");
        } else {
            m.setId(missionId);
            missionDAO.updatePlan(m);
            AuditService.log("UPDATE_MISSION", "Mission", missionId, null, "State: PLANNED");
        }
    }

    public List<Request> getValidatedRequests() throws SQLException {

        return requestDAO.findAll().stream()
                .filter(r -> r.getState() == RequestState.VALIDATED)
                .toList();
    }

    public List<Mission> listMissions() throws SQLException {
        Session.requireAuthenticated();
        return missionDAO.findAll();
    }

    public void markInProgress(Mission m) throws Exception {
        Session.requireRole(Role.ADMIN);
        if (m.getState() != MissionState.PLANNED) throw new Exception("La mission doit être Planifiée.");
        missionDAO.updateProgress(m.getId(), m.getState(), MissionState.IN_PROGRESS, m.getActualArrival(), m.getActualStart(), m.getActualEnd());

        AuditService.log("MISSION_STATE_CHANGE", "Mission", m.getId(), m.getState().name(), MissionState.IN_PROGRESS.name()); // logs
    }

    public void markArrived(Mission m) throws Exception {
        Session.requireRole(Role.ADMIN);
        if (m.getState() != MissionState.IN_PROGRESS) throw new Exception("La mission doit être En cours.");
        missionDAO.updateProgress(m.getId(), m.getState(), MissionState.ARRIVED, java.time.LocalDateTime.now(), m.getActualStart(), m.getActualEnd());

        AuditService.log("MISSION_STATE_CHANGE", "Mission", m.getId(), m.getState().name(), MissionState.ARRIVED.name()); // logs
    }

    public void waitAtDestination(Mission mission) throws Exception {
        Session.requireRole(Role.ADMIN);
        if (mission.getState() != MissionState.ARRIVED) throw new IllegalArgumentException("La mission doit être arrivée.");
        missionDAO.updateProgress(mission.getId(), mission.getState(), MissionState.WAITING,
                mission.getActualArrival(), mission.getActualStart(), mission.getActualEnd());
        AuditService.log("MISSION_STATE_CHANGE", "Mission", mission.getId(), mission.getState().name(), "WAITING");
    }

    public void cancelMission(Mission mission) throws Exception {
        Session.requireRole(Role.ADMIN);
        if (mission.getState() != MissionState.PLANNED && mission.getState() != MissionState.TO_PLAN) {
            throw new IllegalArgumentException("Seule une mission non démarrée peut être annulée.");
        }
        missionDAO.updateProgress(mission.getId(), mission.getState(), MissionState.CANCELLED,
                mission.getActualArrival(), mission.getActualStart(), mission.getActualEnd());
        AuditService.log("MISSION_STATE_CHANGE", "Mission", mission.getId(), mission.getState().name(), "CANCELLED");
    }

    public void startUnloading(Mission m) throws Exception {
        Session.requireRole(Role.ADMIN);
        if (m.getState() != MissionState.ARRIVED && m.getState() != MissionState.WAITING)
            throw new Exception("La mission doit être Arrivée ou En attente.");
        missionDAO.updateProgress(m.getId(), m.getState(), MissionState.UNLOADING, m.getActualArrival(), java.time.LocalDateTime.now(), m.getActualEnd());

        AuditService.log("MISSION_STATE_CHANGE", "Mission", m.getId(), m.getState().name(), MissionState.UNLOADING.name()); // logs
    }

    public void markDone(Mission m) throws Exception {
        Session.requireRole(Role.ADMIN);
        if (m.getState() != MissionState.UNLOADING) throw new Exception("La mission doit être En déchargement.");
        missionDAO.updateProgress(m.getId(), m.getState(), MissionState.DONE, m.getActualArrival(), m.getActualStart(), java.time.LocalDateTime.now());

        AuditService.log("MISSION_STATE_CHANGE", "Mission", m.getId(), m.getState().name(), MissionState.DONE.name()); // logs
    }
}