import com.tms.MainApp;
import com.tms.config.*;
import com.tms.dao.*;
import com.tms.model.*;
import com.tms.service.*;
import com.tms.util.*;
import javafx.application.Platform;
import javafx.animation.*;
import javafx.scene.control.*;
import javafx.stage.*;
import javafx.util.Duration;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.*;

class FinalQaCheck {
    static void check(boolean result, String label) {
        if (!result) throw new AssertionError(label);
        System.out.println("PASS " + label);
    }

    static long count(String query) throws Exception {
        try (var statement = Database.getConnection().createStatement(); var rows = statement.executeQuery(query)) {
            rows.next();
            return rows.getLong(1);
        }
    }

    static Client client(String name, String email) throws Exception {
        Client c = new Client();
        c.setName(name);
        c.setEmail(email);
        new ClientService().createClient(c);
        return c;
    }

    static Request draft(Client client) throws Exception {
        Request r = new Request();
        r.setType(RequestType.TRANSPORT_ONLY);
        r.setClient(client);
        new RequestService().createRequest(r);
        return r;
    }

    static void chooseFirstLogin(boolean accept) throws Exception {
        Platform.setImplicitExit(false);
        var done = new CompletableFuture<Void>();
        Platform.startup(() -> {
            var stage = new Stage();
            try {
                new MainApp().start(stage);
                var root = stage.getScene().getRoot();
                ((TextField) root.lookup("#usernameField")).setText("admin");
                ((PasswordField) root.lookup("#passwordField")).setText("admin123");

                var ticker = new Timeline();
                var seen = new java.util.HashSet<Window>();
                ticker.getKeyFrames().add(new KeyFrame(Duration.millis(75), e -> {
                    try {
                        for (Window window : java.util.List.copyOf(Window.getWindows())) {
                            if (window == stage || !window.isShowing() || seen.contains(window)
                                    || !(window.getScene().getRoot() instanceof DialogPane pane)) continue;
                            var buttons = pane.getButtonTypes();
                            boolean welcome = buttons.size() == 2 && buttons.stream().anyMatch(type -> type.getButtonData() == ButtonBar.ButtonData.CANCEL_CLOSE);
                            if (welcome) {
                                seen.add(window);
                                var data = accept ? ButtonBar.ButtonData.OK_DONE : ButtonBar.ButtonData.CANCEL_CLOSE;
                                ButtonType choice = buttons.stream().filter(type -> type.getButtonData() == data).findFirst().orElseThrow();
                                ((Button) pane.lookupButton(choice)).fire();
                                if (!accept) {
                                    ticker.stop();
                                    inspectDashboard(stage);
                                stage.close();
                                    done.complete(null);
                                }
                            } else if (accept && buttons.contains(ButtonType.OK)) {
                                seen.add(window);
                                ((Button) pane.lookupButton(ButtonType.OK)).fire();
                                ticker.stop();
                                inspectDashboard(stage);
                                stage.close();
                                done.complete(null);
                            }
                        }
                    } catch (Throwable error) {
                        done.completeExceptionally(error);
                    }
                }));
                ticker.setCycleCount(Animation.INDEFINITE);
                ticker.play();
                ((Button) root.lookup("#loginButton")).fire();
            } catch (Throwable failure) {
                done.completeExceptionally(failure);
            }
        });
        try { done.get(25, TimeUnit.SECONDS); } finally { Platform.exit(); }
    }

    static void inspectDashboard(Stage stage) {
        var dashboard = stage.getScene().getRoot();
        check(stage.getTitle().equals("TMS (Beta)") && !stage.getIcons().isEmpty(), "dashboard name and logo");
        var column = (javafx.scene.layout.VBox) dashboard;
        var toolbar = (javafx.scene.layout.HBox) column.getChildren().get(0);
        var sections = toolbar.getChildren().stream().filter(n -> n.getStyleClass().contains("navigation-button")).toList();
        check(sections.size()==6, "six navigation controls");
        for (var node : sections) ((ToggleButton) node).fire();
        var toggle = (ToggleButton) dashboard.lookup("#navigationMode");
        boolean compact = toggle.isSelected();
        if (!compact) toggle.fire();
        check(sections.stream().map(n -> (ToggleButton)n).allMatch(n -> n.getText().isEmpty() && n.getTooltip()!=null),
                "compact mode shows icons and tooltips");
        if (!compact) toggle.fire();
        ((Button) dashboard.lookup("#searchShortcut")).fire();
        check(((TabPane) dashboard.lookup(".secondary-tabs")).getSelectionModel().getSelectedIndex()==0,
                "search shortcut selects the Search tab");
        MenuButton language = (MenuButton) dashboard.lookup("#languageMenu");
        var original = language.getItems().stream().map(item -> (RadioMenuItem)item).filter(RadioMenuItem::isSelected)
                .findFirst().orElseThrow();
        for (int i=0;i<3;i++) {
            var choice = (RadioMenuItem) language.getItems().get(i);
            choice.fire();
            check(choice.isSelected() && dashboard.getEffectiveNodeOrientation() ==
                    (i==2 ? javafx.geometry.NodeOrientation.RIGHT_TO_LEFT : javafx.geometry.NodeOrientation.LEFT_TO_RIGHT),
                    "language selection and orientation: " + choice.getText());
        }
        original.fire();
        stage.setMaximized(true);
        stage.setMaximized(false);
        stage.setWidth(1260);
        dashboard.applyCss();
        dashboard.layout();
    }

    interface Checked { void run() throws Exception; }
    static void reject(Checked operation, String label) throws Exception {
        try { operation.run(); } catch (Exception expected) { check(true, label); return; }
        throw new AssertionError(label);
    }

    public static void main(String[] args) throws Exception {
        boolean accept = args[0].equals("accept");
        try (var connection = Database.openConnection();
             var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT DATABASE(), (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE())")) {
            rows.next();
            if (rows.getString(1) == null || !rows.getString(1).matches("tms_final_qa_[a-z0-9_]+") || rows.getInt(2) != 0) {
                throw new IllegalArgumentException("Use a newly created, empty, disposable tms_final_qa_ schema.");
            }
        }
        DatabaseInitializer.initialize();
        DatabaseInitializer.initialize();
        check(count("SELECT COUNT(*) FROM clients") == 0 && count("SELECT COUNT(*) FROM users")==1, "idempotent fresh initialization with zero business data");
        var auth = new AuthService();
        reject(() -> auth.login("admin", "invalid"), "incorrect password refused");
        reject(() -> auth.login("", ""), "empty credentials refused");
        check(auth.login("admin","admin123").hasRole(Role.FINANCIER), "default credentials and finance role");
        chooseFirstLogin(accept);
        var demo = new DemoDAO();
        var current = Session.getUser();
        check(current != null && !demo.claimWelcome(), "first login prompt is recorded once");
        check(count("SELECT COUNT(*) FROM clients") == (accept ? 50 : 0), accept ? "welcome acceptance creates sample rows" : "welcome decline leaves a clean database");
        int actor = current.getId();
        demo.apply(DemoDAO.Action.GENERATE, actor);
        demo.apply(DemoDAO.Action.GENERATE, actor);
        check(count("SELECT COUNT(*) FROM clients") == 50 && count("SELECT COUNT(DISTINCT state) FROM missions") == 8,
                "later generation, duplicate prevention and all mission statuses");
        var clients = new ClientService();
        var requests = new RequestService();
        var plans = new PlanningService();
        var finance = new FinanceService();
        var fleet = new FleetService();
        var profile = new ProfileService();
        profile.save(new User.Profile("Salma", "QA", java.time.LocalDate.of(1990, 2, 1), "QA000", "qa@example.invalid", null));
        check(profile.load().firstName().equals("Salma"), "profile save and reload");
        reject(() -> profile.save(new User.Profile(null,null,java.time.LocalDate.now().plusDays(1),null,null,null)), "future profile date rejected");
        Session.end();
        reject(profile::load, "profile access denied after session ends");
        Session.start(auth.login("admin","admin123"));
        var reader = new User();
        reader.setId(actor);
        reader.getRoles().add(Role.READER);
        Session.start(reader);
        reject(() -> clients.createClient(new Client()), "reader cannot create clients");
        reject(() -> new DependencyDAO().inspect(DependencyDAO.Entity.CLIENT, 1), "reader cannot request destructive deletion");
        Session.start(current);
        var activity = Session.class.getDeclaredField("lastActivity");
        activity.setAccessible(true);
        activity.set(null, java.time.Instant.now().minus(java.time.Duration.ofMinutes(31)));
        reject(clients::listClients, "expired session cannot continue reading client data");
        Session.start(current);

        var customer = client("Café الأطلس", "workflow@example.invalid");
        var invalidClient = new Client();
        invalidClient.setName("QA invalid");
        invalidClient.setPhone("00-no");
        reject(() -> clients.createClient(invalidClient), "invalid phone rejected");
        invalidClient.setPhone(null);
        invalidClient.setEmail("bad");
        reject(() -> clients.createClient(invalidClient), "invalid email rejected");
        reject(() -> client("Café الأطلس","workflow@example.invalid"), "duplicate contact refused");
        customer.setAddress("Rabat — حي الرياض");
        clients.updateClient(customer);
        clients.setArchived(customer, true);
        clients.setArchived(customer, false);
        check(count("SELECT COUNT(*) FROM client_periods WHERE client_id="+customer.getId()) == 2, "archive and reactivation retain separate working periods");
        check(clients.listClients().stream().anyMatch(c -> c.getId()==customer.getId() && c.getAddress().contains("الرياض")), "Unicode address persists");

        var vehicle = new Vehicle();
        vehicle.setPlate("QA-WORKFLOW");
        vehicle.setType("Fourgon");
        vehicle.setModel("QA");
        vehicle.setVehicleCondition("Bon état");
        vehicle.setPurchaseCondition("USED");
        vehicle.setPurchaseDate(java.time.LocalDate.now());
        vehicle.setCapacityKg(new java.math.BigDecimal("850"));
        fleet.createVehicle(vehicle);
        var driver = new Driver();
        driver.setFullName("Chauffeur QA");
        driver.setPhone("+212 611 00 11 00");
        driver.setLicenseNumber("QA-L1");
        driver.setLicenseValidUntil(java.time.LocalDate.now().plusYears(1));
        fleet.createDriver(driver);
        fleet.assignVehicle(driver, vehicle);
        final var assigned = fleet.listDrivers().stream().filter(d -> d.getId()==driver.getId()).findFirst().orElseThrow();
        check(assigned.getVehicleId().equals(vehicle.getId()), "vehicle assignment persists");
        var request = draft(customer);
        request.setQuantity(-1);
        reject(() -> requests.updateDraft(request), "negative quantity rejected");
        request.setQuantity(15);
        request.setWeightPerItem(new java.math.BigDecimal("40"));
        request.setLoadDescription("Cartons scolaires — طنجة");
        requests.updateDraft(request);
        requests.validateRequest(request);
        var validated = requests.listRequests().stream().filter(r -> r.getId()==request.getId()).findFirst().orElseThrow();
        check(validated.getTotalWeight().intValueExact()==600, "total weight calculation");
        var date = java.time.LocalDate.now();
        var filtered = requests.searchRequests(new RequestSearchCriteria("الأطلس",RequestType.TRANSPORT_ONLY,RequestState.VALIDATED,date.minusDays(1),date.plusDays(1)));
        check(filtered.stream().anyMatch(r -> r.getId()==request.getId()) &&
              requests.searchRequests(new RequestSearchCriteria("Café",null,null,null,null)).stream().anyMatch(r -> r.getId()==request.getId()) &&
              requests.searchRequests(new RequestSearchCriteria("طنجة",null,null,null,null)).stream().anyMatch(r -> r.getId()==request.getId()) &&
              requests.searchRequests(new RequestSearchCriteria(Integer.toString(request.getId()),null,null,null,null)).stream().anyMatch(r -> r.getId()==request.getId()),
                "Arabic, accented, partial, date, status and ID searches match the workflow request");
        check(requests.searchRequests(new RequestSearchCriteria("NO_MATCH_490507",null,null,null,null)).isEmpty(), "empty search result");
        var now = java.time.LocalDateTime.now().withSecond(0).withNano(0);
        reject(() -> plans.planMission(validated,vehicle,assigned,now.plusHours(2),now), "inverted scheduling dates rejected");
        validated.setQuantity(500);
        reject(() -> plans.planMission(validated,vehicle,assigned,now,now.plusHours(2)), "capacity limit enforced");
        validated.setQuantity(15);
        plans.planMission(validated,vehicle,assigned,now,now.plusHours(2));
        reject(() -> plans.planMission(validated,vehicle,assigned,now,now.plusHours(2)), "overlapping resources rejected");
        reject(() -> requests.cancelRequest(validated), "request with a mission cannot be cancelled");
        var mission = plans.listMissions().stream().filter(m -> m.getRequest().getId()==request.getId()).findFirst().orElseThrow();
        final int mid = mission.getId();
        reject(() -> plans.markDone(mission), "planned mission cannot jump to completed");
        plans.markInProgress(mission);
        reject(() -> plans.markInProgress(mission), "stale mission status cannot overwrite a newer status");
        plans.markArrived(plans.listMissions().stream().filter(m -> m.getId()==mid).findFirst().orElseThrow());
        plans.waitAtDestination(plans.listMissions().stream().filter(m -> m.getId()==mid).findFirst().orElseThrow());
        check(plans.listMissions().stream().anyMatch(m -> m.getId()==mid && m.getState()==MissionState.WAITING),
                "arrival can transition to waiting");
        plans.startUnloading(plans.listMissions().stream().filter(m -> m.getId()==mid).findFirst().orElseThrow());
        plans.markDone(plans.listMissions().stream().filter(m -> m.getId()==mid).findFirst().orElseThrow());
        check(requests.listRequests().stream().anyMatch(r -> r.getId()==request.getId() && r.getState()==RequestState.CLOSED),
                "completing the final mission closes its request");
        finance.announcePayment(validated,new java.math.BigDecimal("2450.50"));
        var pay = finance.listPayments().stream().filter(p -> p.getRequest().getId()==request.getId()).findFirst().orElseThrow();
        finance.confirmPayment(pay);
        reject(() -> finance.rejectPayment(pay), "stale payment cannot reverse confirmed revenue");
        finance.addExpense(mission,"Carburant",new java.math.BigDecimal("213.75"),date,"QA-FUEL");
        finance.addExpense(mission,"Péage",new java.math.BigDecimal("41.20"),date,"QA-TOLL");
        var stats = new AnalyticsService().loadSnapshot();
        check(stats.getCount(RequestState.CLOSED)==19 && stats.getMissionCount(MissionState.DONE)==19,
                "request and mission totals reflect end-to-end completion");
        try (var query=Database.getConnection().createStatement();
             var totals=query.executeQuery("SELECT (SELECT SUM(amount) FROM payments WHERE state='CONFIRMED'),(SELECT SUM(amount) FROM expenses)")) {
            totals.next();
            check(stats.getConfirmedRevenue().compareTo(totals.getBigDecimal(1))==0
                    && stats.getExpenses().compareTo(totals.getBigDecimal(2))==0
                    && stats.getNetCash().compareTo(totals.getBigDecimal(1).subtract(totals.getBigDecimal(2)))==0,
                    "gross revenue, expenses and net cash match independent SQL totals");
        }

        if (accept) {
            var path = java.nio.file.Path.of(args[1]);
            var sampleRows = new java.util.ArrayList<List<Object>>();
            for(var r : requests.listRequests()) sampleRows.add(List.of(r.getId(), r.getClient().getName(), r.getCreatedAt(),
                    new ExcelWorkbook.Status(r.getState().name(),r.getState().getLabel())));
            ExcelWorkbook.write(java.nio.file.Files.newOutputStream(path), List.of(
                new ExcelWorkbook.Sheet("Demandes","TMS — Demandes","2026",List.of("ID","Client","Date","État"), sampleRows),
                new ExcelWorkbook.Sheet("Finance","TMS — Finance","",List.of("Indicateur","Montant"),List.of(
                    List.of("Recettes",new ExcelWorkbook.Currency(stats.getConfirmedRevenue())),
                    List.of("Dépenses",new ExcelWorkbook.Currency(stats.getExpenses())),
                    List.of("Solde",new ExcelWorkbook.Currency(stats.getNetCash()))))),false,"2026-12-15","Enregistrements");
            check(java.nio.file.Files.size(path)>0,"real workflow data exported to two-sheet native Excel");
        }

        var dependencies = new DependencyDAO();
        var preview = dependencies.inspect(DependencyDAO.Entity.CLIENT, customer.getId());
        check(preview.highImpact() && preview.links().stream().map(DependencyDAO.Link::entity).distinct().count()==5,
                "deletion warning includes periods, requests, missions, payments and expenses");
        reject(() -> dependencies.delete(preview,false), "high-impact deletion requires a second confirmation");
        finance.addExpense(mission,"QA", new java.math.BigDecimal("1.00"), date,"QA-STALE");
        reject(() -> dependencies.delete(preview,true), "a stale deletion preview cannot delete newly linked records");
        check(count("SELECT COUNT(*) FROM clients WHERE id="+customer.getId())==1, "failed deletion preserves parent");
        dependencies.delete(dependencies.inspect(DependencyDAO.Entity.CLIENT,customer.getId()),true);
        check(count("SELECT COUNT(*) FROM clients WHERE id="+customer.getId())==0
                && count("SELECT COUNT(*) FROM requests WHERE id="+request.getId())==0
                && count("SELECT COUNT(*) FROM missions WHERE id="+mid)==0
                && count("SELECT COUNT(*) FROM payments WHERE id="+pay.getId())==0
                && count("SELECT COUNT(*) FROM expenses WHERE mission_id="+mid)==0
                && count("SELECT COUNT(*) FROM vehicles WHERE id="+vehicle.getId())==1
                && count("SELECT COUNT(*) FROM drivers WHERE id="+driver.getId())==1,
                "forced client deletion removes dependent graph and leaves shared resources");
        check(count("SELECT COUNT(*) FROM audit_log WHERE action='PERMANENT_DELETE' AND entity_id="+customer.getId()+" AND user_id="+actor)==1,
                "grouped deletion records actor and parent ID in audit");
        var cancelClient = client("Cancel fixture","cancel@example.invalid");
        var cancelRequest = draft(cancelClient);
        requests.validateRequest(cancelRequest);
        var cancelValidated = requests.listRequests().stream().filter(r -> r.getId()==cancelRequest.getId()).findFirst().orElseThrow();
        plans.planMission(cancelValidated,vehicle,assigned,now,now.plusHours(2));
        var cancelMission = plans.listMissions().stream().filter(m -> m.getRequest().getId()==cancelRequest.getId()).findFirst().orElseThrow();
        plans.cancelMission(cancelMission);
        check(plans.listMissions().stream().anyMatch(m -> m.getId()==cancelMission.getId() && m.getState()==MissionState.CANCELLED),
                "unstarted mission can be cancelled");
        dependencies.delete(dependencies.inspect(DependencyDAO.Entity.CLIENT,cancelClient.getId()),true);
        var vehiclePlan = dependencies.inspect(DependencyDAO.Entity.VEHICLE,vehicle.getId());
        dependencies.delete(vehiclePlan,false);
        check(count("SELECT COUNT(*) FROM drivers WHERE id="+driver.getId()+" AND vehicle_id IS NULL")==1,
                "deleting a vehicle detaches its assignment without deleting the driver");
        dependencies.delete(dependencies.inspect(DependencyDAO.Entity.DRIVER,driver.getId()),false);
        var permanent = client("Real fixture","independent@example.invalid");
        var demoClient = clients.listClients().stream().filter(c -> c.getId()!=permanent.getId()).findFirst().orElseThrow();
        var link = draft(demoClient);
        reject(() -> demo.apply(DemoDAO.Action.DELETE,actor),"real request pointing to demo blocks transaction");
        check(count("SELECT COUNT(*) FROM missions")==50,"blocked cleanup rolls all intermediate deletes back");
        link.setClient(permanent);
        requests.updateDraft(link);
        demo.apply(DemoDAO.Action.REGENERATE,actor);
        demo.apply(DemoDAO.Action.DELETE,actor);
        check(count("SELECT COUNT(*) FROM clients")==1 && count("SELECT COUNT(*) FROM requests")==1,
                "demo regeneration and cleanup preserve the independent real fixture");
        try (var insert = Database.getConnection().prepareStatement("""
                INSERT INTO requests(type,client_id,state,load_description)
                WITH RECURSIVE sequence(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM sequence WHERE n<600)
                SELECT 'TRANSPORT_ONLY',?,'DRAFT','QA BULK' FROM sequence
                """)) {
            insert.setInt(1,permanent.getId());
            check(insert.executeUpdate()==600,"large fixture has 600 additional requests");
        }
        check(requests.searchRequests(new RequestSearchCriteria("QA BULK",null,RequestState.DRAFT,null,null)).size()==500
                && new AnalyticsService().loadSnapshot().getTotalRequests()==601,
                "large-data search caps displayed rows while analytics counts every record");
    }
}