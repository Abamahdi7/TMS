package com.tms;

import com.tms.controller.AccountMenu;
import com.tms.controller.FinanceController;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.NodeOrientation;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;
import java.util.prefs.Preferences;
import com.tms.controller.LoginController;
import com.tms.controller.PlanningController;
import com.tms.controller.SearchController;
import com.tms.controller.AuditController;
import com.tms.controller.AnalyticsController;
import com.tms.util.Session;
import com.tms.util.UiLanguage;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class MainApp extends Application {
    private static final String APPLICATION_NAME = "TMS (Beta)";

    private static final Preferences PREFERENCES = Preferences.userNodeForPackage(MainApp.class);
    private Stage primaryStage;
    private Image logo;

    @Override
    public void start(Stage stage) throws Exception {
        this.primaryStage = stage;
        logo = new Image(getClass().getResource("/com/tms/view/branding/tms-logo.png").toExternalForm());
        stage.getIcons().setAll(logo);
        stage.setTitle(APPLICATION_NAME);
        showLogin();
        stage.show();
    }

    private void showLogin() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/tms/view/LoginView.fxml"));
            Parent root = loader.load();
            LoginController ctrl = loader.getController();
            ctrl.setOnSuccess(() -> {
                showDashboard();
                javafx.application.Platform.runLater(() ->
                        com.tms.controller.DemoDialog.welcome(primaryStage, this::showDashboard));
            });
            UiLanguage.translateTree(root);
            VBox login = (VBox) root;
            var header = (HBox) login.getChildren().get(0);
            header.setSpacing(10);
            header.getStyleClass().add("app-header");
            header.getChildren().add(0, logoView(44));
            header.getChildren().add(languageMenu(login, () -> {}));
            UiLanguage.orient(login);
            Scene scene = new Scene(root, 540, 660);
            applyTheme(scene);
            primaryStage.setScene(scene);
            primaryStage.setMinWidth(540);
            primaryStage.setMinHeight(660);
            primaryStage.sizeToScene();
            primaryStage.centerOnScreen();
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Cannot load LoginView.fxml", e);
        }
    }

    private void showDashboard() {
        TabPane tabPane = new TabPane();

        try {
            // Tab 1: Clients
            FXMLLoader loader1 = new FXMLLoader(getClass().getResource("/com/tms/view/ClientsView.fxml"));
            Tab tab1 = new Tab("Clients", loader1.load());

            // Tab 2: Fleet
            FXMLLoader loader2 = new FXMLLoader(getClass().getResource("/com/tms/view/FleetView.fxml"));
            Tab tab2 = new Tab("Flotte", loader2.load());

            // Tab 3: Requests
            FXMLLoader loader3 = new FXMLLoader(getClass().getResource("/com/tms/view/RequestsView.fxml"));
            Tab tab3 = new Tab("Demandes", loader3.load());

            // Tab 4: Planning
            FXMLLoader loader4 = new FXMLLoader(getClass().getResource("/com/tms/view/PlanningView.fxml"));
            Tab tab4 = new Tab("Planification", loader4.load());
            PlanningController planCtrl = loader4.getController();
            tab4.setOnSelectionChanged(event -> {
                if (tab4.isSelected()) planCtrl.refreshData();
            });

            // Tab 5: Finance
            FXMLLoader loader5 = new FXMLLoader(getClass().getResource("/com/tms/view/FinanceView.fxml"));
            Tab tab5 = new Tab("Finance", loader5.load());
            FinanceController finCtrl = loader5.getController();
            tab5.setOnSelectionChanged(event -> {
                if (tab5.isSelected()) finCtrl.refreshData();
            });

            // Tab 5: Recherche
            FXMLLoader loader6 = new FXMLLoader(getClass().getResource("/com/tms/view/SearchView.fxml"));
            Tab tab6 = new Tab("Recherche", loader6.load());
            SearchController searchCtrl = loader6.getController();
            tab6.setOnSelectionChanged(event -> {
                if (tab6.isSelected()) searchCtrl.loadData(); // Refresh on click
            });


            // Tab 7: Audit Log
            FXMLLoader loader7 = new FXMLLoader(getClass().getResource("/com/tms/view/AuditView.fxml"));
            Tab tab7 = new Tab("Journal d'Audit", loader7.load());
            AuditController auditCtrl = loader7.getController();
            tab7.setOnSelectionChanged(event -> {
                if (tab7.isSelected()) auditCtrl.loadData();
            });

            FXMLLoader loader8 = new FXMLLoader(getClass().getResource("/com/tms/view/AnalyticsView.fxml"));
            Tab tab8 = new Tab("Analyses & Rapports", loader8.load());
            AnalyticsController analyticsCtrl = loader8.getController();
            tab8.setOnSelectionChanged(event -> {
                if (tab8.isSelected()) analyticsCtrl.refreshData();
            });

            var requestController = (com.tms.controller.RequestController) loader3.getController();
            tab3.setOnSelectionChanged(event -> {
                if (tab3.isSelected()) requestController.refreshClientCombo();
            });
            TabPane tools = new TabPane(tab6, tab7, tab8);
            tools.getStyleClass().add("secondary-tabs");
            tools.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
            Tab operations = new Tab("Suivi et rapports", tools);
            operations.setOnSelectionChanged(event -> {
                if (!operations.isSelected()) return;
                Tab active = tools.getSelectionModel().getSelectedItem();
                if (active == tab6) searchCtrl.loadData();
                if (active == tab7) auditCtrl.loadData();
                if (active == tab8) analyticsCtrl.refreshData();
            });
            tabPane.getTabs().addAll(tab1, tab2, tab3, tab4, tab5, operations);
            VBox dashboard = createDashboard(tabPane, () -> {
                tools.getSelectionModel().select(tab6);
                tabPane.getSelectionModel().select(operations);
                searchCtrl.loadData();
            }, () -> {
                if (operations.isSelected() && tools.getSelectionModel().getSelectedItem() == tab8) {
                    analyticsCtrl.refreshData();
                }
            });
            Scene scene = new Scene(dashboard, 1440, 900);
            applyTheme(scene);
            primaryStage.setScene(scene);
            primaryStage.setTitle(APPLICATION_NAME);
            primaryStage.setMinWidth(1180);
            primaryStage.setMinHeight(760);
            primaryStage.centerOnScreen();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private VBox createDashboard(TabPane pages, Runnable searchAction, Runnable languageChanged) {
        var compact = new SimpleBooleanProperty(PREFERENCES.getBoolean("compactNavigation", false));
        compact.addListener((observable, previous, value) -> PREFERENCES.putBoolean("compactNavigation", value));
        StackPane content = new StackPane(pages.getSelectionModel().getSelectedItem().getContent());
        content.setId("dashboardContent");
        HBox header = new HBox(7);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        header.getStyleClass().add("app-header");
        VBox dashboard = new VBox(header, content);
        dashboard.getStyleClass().add("app-shell");
        VBox.setVgrow(content, Priority.ALWAYS);

        ImageView mark = logoView(36);
        ToggleButton toggle = new ToggleButton("", icon("M2 4h14M2 9h10M2 14h14"));
        toggle.setId("navigationMode");
        toggle.getStyleClass().add("toolbar-button");
        describe(toggle, "Navigation compacte");
        toggle.selectedProperty().bindBidirectional(compact);
        header.getChildren().addAll(mark, toggle);

        String[] paths = {
                "M2 16v-3q0-3 4-3h4q4 0 4 3v3M8 8a3 3 0 1 0 0-6a3 3 0 1 0 0 6",
                "M1 4h10v10H1zM11 7h4l2 3v4h-6M4 15a1.5 1.5 0 1 0 0 .1M14 15a1.5 1.5 0 1 0 0 .1",
                "M4 2h7l3 3v11H4zM7 8h4M7 11h4",
                "M2 4h14v12H2zM2 7h14M6 2v4M12 2v4M6 11l2 2 4-4",
                "M2 5h14v10H2zM2 8h14M5 12h3",
                "M2 2v14h14M6 13V9M10 13V5M14 13V7"
        };
        ToggleGroup group = new ToggleGroup();
        for (int index = 0; index < pages.getTabs().size(); index++) {
            Tab page = pages.getTabs().get(index);
            var label = UiLanguage.binding(page.getText());
            ToggleButton section = new ToggleButton("", icon(paths[index]));
            section.getStyleClass().add("navigation-button");
            section.setToggleGroup(group);
            section.setUserData(page);
            section.textProperty().bind(javafx.beans.binding.Bindings.when(compact).then("").otherwise(label));
            section.accessibleTextProperty().bind(label);
            Tooltip hint = new Tooltip();
            hint.textProperty().bind(label);
            section.tooltipProperty().bind(javafx.beans.binding.Bindings.when(compact).then(hint).otherwise((Tooltip) null));
            section.setOnAction(event -> {
                pages.getSelectionModel().select(page);
                section.setSelected(true);
            });
            header.getChildren().add(section);
        }
        group.selectToggle(group.getToggles().get(0));
        pages.getSelectionModel().selectedItemProperty().addListener((observable, previous, selected) -> {
            if (selected == null) return;
            content.getChildren().setAll(selected.getContent());
            group.getToggles().stream().filter(item -> item.getUserData() == selected)
                    .findFirst().ifPresent(group::selectToggle);
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button search = new Button("", icon("M8 2a6 6 0 1 0 0 12a6 6 0 1 0 0-12M12.5 12.5L17 17"));
        search.setId("searchShortcut");
        search.textProperty().bind(UiLanguage.binding("Recherche"));
        search.getStyleClass().add("toolbar-button");
        describe(search, "Recherche");
        search.setOnAction(event -> searchAction.run());
        var account = new AccountMenu(primaryStage, dashboard, compact, this::showDashboard, () -> {
            Session.end();
            showLogin();
        });
        header.getChildren().addAll(spacer, search, languageMenu(dashboard, languageChanged),
                account.create(icon("M9 2a7 7 0 1 0 0 14a7 7 0 1 0 0-14M5 14q0-4 4-4t4 4M9 9a2 2 0 1 0 0-4a2 2 0 1 0 0 4")));
        UiLanguage.translateTree(pages);
        UiLanguage.orient(dashboard);
        return dashboard;
    }

    private ImageView logoView(double size) {
        ImageView view = new ImageView(logo);
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        view.setAccessibleText("TMS");
        return view;
    }

    private javafx.scene.control.MenuButton languageMenu(Parent root, Runnable changed) {
        return UiLanguage.menu(root, icon("M9 1a8 8 0 1 0 0 16a8 8 0 1 0 0-16M1 9h16M9 1C4 5 4 13 9 17M9 1c5 4 5 12 0 16"), changed);
    }

    private void describe(javafx.scene.control.Labeled button, String label) {
        Tooltip tooltip = new Tooltip();
        tooltip.textProperty().bind(UiLanguage.binding(label));
        button.setTooltip(tooltip);
        button.accessibleTextProperty().bind(UiLanguage.binding(label));
    }

    private SVGPath icon(String path) {
        SVGPath icon = new SVGPath();
        icon.setContent(path);
        icon.getStyleClass().add("navigation-icon");
        return icon;
    }

    private void applyTheme(Scene scene) {
        var stylesheet = getClass().getResource("/com/tms/view/tms.css");
        if (stylesheet != null) scene.getStylesheets().add(stylesheet.toExternalForm());
    }

    public static void main(String[] args) {
        launch(args);
    }
}