package com.tms.controller;

import com.tms.model.Role;
import com.tms.model.User;
import com.tms.service.ProfileService;
import com.tms.util.Session;
import com.tms.util.UiLanguage;
import javafx.beans.property.BooleanProperty;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.stream.Collectors;

import static com.tms.util.UiLanguage.text;

public final class AccountMenu {
    private final Window owner;
    private final Node dashboard;
    private final BooleanProperty compact;
    private final Runnable refreshDashboard;
    private final Runnable logout;
    private final ProfileService profiles = new ProfileService();

    public AccountMenu(Window owner, Node dashboard, BooleanProperty compact,
                       Runnable refreshDashboard, Runnable logout) {
        this.owner = owner;
        this.dashboard = dashboard;
        this.compact = compact;
        this.refreshDashboard = refreshDashboard;
        this.logout = logout;
    }

    public MenuButton create(Node icon) {
        MenuButton button = new MenuButton("", icon);
        button.setId("accountMenu");
        button.getStyleClass().add("icon-menu");
        button.accessibleTextProperty().bind(UiLanguage.binding("Compte utilisateur"));
        button.setTooltip(tooltip("Compte utilisateur"));
        button.getItems().addAll(item("Mon profil", this::showProfile),
                item("Paramètres du compte", this::showSettings),
                new SeparatorMenuItem(), item("Déconnexion", this::confirmLogout));
        return button;
    }

    private MenuItem item(String label, Runnable action) {
        MenuItem item = new MenuItem();
        item.textProperty().bind(UiLanguage.binding(label));
        item.setOnAction(event -> action.run());
        return item;
    }

    private Tooltip tooltip(String label) {
        Tooltip tip = new Tooltip();
        tip.textProperty().bind(UiLanguage.binding(label));
        return tip;
    }

    private void showProfile() {
        User.Profile profile;
        try {
            profile = profiles.load();
        } catch (Exception error) {
            Alert dialog = new Alert(Alert.AlertType.ERROR, text("Le profil est indisponible."));
            prepare(dialog, "Mon profil");
            dialog.showAndWait();
            return;
        }

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(10);
        form.setPadding(new Insets(8));
        TextField firstName = field(form, 0, "Prénom", profile.firstName());
        TextField lastName = field(form, 1, "Nom", profile.lastName());
        DatePicker birth = new DatePicker(profile.birthDate());
        birth.setEditable(false);
        birth.setMaxWidth(Double.MAX_VALUE);
        Button clearDate = new Button(text("Effacer la date"));
        clearDate.setOnAction(event -> birth.setValue(null));
        var birthRow = new javafx.scene.layout.HBox(8, birth, clearDate);
        javafx.scene.layout.HBox.setHgrow(birth, Priority.ALWAYS);
        row(form, 2, "Date de naissance", birthRow);
        PasswordField nationalId = new PasswordField();
        nationalId.setText(profile.nationalId() == null ? "" : profile.nationalId());
        TextField shownId = new TextField(nationalId.getText());
        shownId.textProperty().bindBidirectional(nationalId.textProperty());
        CheckBox reveal = new CheckBox(text("Afficher la CIN"));
        shownId.visibleProperty().bind(reveal.selectedProperty());
        shownId.managedProperty().bind(reveal.selectedProperty());
        nationalId.visibleProperty().bind(reveal.selectedProperty().not());
        nationalId.managedProperty().bind(reveal.selectedProperty().not());
        var identity = new javafx.scene.layout.HBox(8, nationalId, shownId, reveal);
        javafx.scene.layout.HBox.setHgrow(nationalId, Priority.ALWAYS);
        javafx.scene.layout.HBox.setHgrow(shownId, Priority.ALWAYS);
        row(form, 3, "Numéro de CIN", identity);
        TextField email = field(form, 4, "Email", profile.email());
        TextField phone = field(form, 5, "Téléphone", profile.phone());
        User current = Session.getUser();
        row(form, 6, "Identifiant", new Label(current.getUsername()));
        row(form, 7, "Rôle", new Label(current.getRoles().stream().map(this::roleName).sorted()
                .collect(Collectors.joining(" · "))));

        Label errorLabel = new Label();
        errorLabel.setWrapText(true);
        errorLabel.setStyle("-fx-text-fill: #991b1b;");
        Dialog<Void> dialog = new Dialog<>();
        prepare(dialog, "Mon profil");
        dialog.getDialogPane().setContent(new VBox(8, form, errorLabel));
        dialog.getDialogPane().setMinWidth(480);
        ButtonType save = new ButtonType(text("Enregistrer"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(text("Annuler"), ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(save, cancel);
        dialog.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION, event -> {
            try {
                profiles.save(new User.Profile(firstName.getText(), lastName.getText(), birth.getValue(),
                        nationalId.getText(), email.getText(), phone.getText()));
            } catch (IllegalArgumentException invalid) {
                errorLabel.setText(text(invalid.getMessage()));
                event.consume();
            } catch (Exception error) {
                errorLabel.setText(text("Impossible d’enregistrer le profil."));
                event.consume();
            }
        });
        dialog.showAndWait();
    }

    private String roleName(Role role) {
        return text(switch (role) {
            case ADMIN -> "Administrateur";
            case COORD -> "Coordinateur";
            case COMMERCIAL -> "Commercial";
            case FINANCIER -> "Financier";
            case READER -> "Lecture seule";
        });
    }

    private TextField field(GridPane form, int index, String title, String value) {
        TextField field = new TextField(value == null ? "" : value);
        row(form, index, title, field);
        return field;
    }

    private void row(GridPane form, int index, String title, Node control) {
        Label label = new Label(text(title));
        label.setLabelFor(control);
        form.addRow(index, label, control);
        GridPane.setHgrow(control, Priority.ALWAYS);
    }

    private void showSettings() {
        Dialog<Void> dialog = new Dialog<>();
        prepare(dialog, "Paramètres du compte");
        CheckBox mode = new CheckBox();
        mode.textProperty().bind(UiLanguage.binding("Navigation compacte"));
        mode.setSelected(compact.get());
        mode.selectedProperty().addListener((observable, previous, value) -> compact.set(value));
        var content = new VBox(10, mode);
        if (Session.isLoggedIn() && Session.getUser().hasRole(Role.ADMIN)) {
            Button demo = new Button(text("Données de démonstration"));
            demo.setOnAction(event -> {
                dialog.close();
                DemoDialog.manage(owner, refreshDashboard);
            });
            content.getChildren().add(demo);
        }
        content.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(content);
        ButtonType close = new ButtonType(text("Fermer"), ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(close);
        var closeButton = (Button) dialog.getDialogPane().lookupButton(close);
        closeButton.textProperty().bind(UiLanguage.binding("Fermer"));
        dialog.showAndWait();
    }

    private void confirmLogout() {
        ButtonType yes = new ButtonType(text("Déconnexion"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(text("Annuler"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION, text("Voulez-vous fermer la session ?"), yes, cancel);
        prepare(dialog, "Déconnexion");
        ((Button) dialog.getDialogPane().lookupButton(yes)).setDefaultButton(false);
        ((Button) dialog.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
        if (dialog.showAndWait().orElse(cancel) == yes) logout.run();
    }

    private void prepare(Dialog<?> dialog, String title) {
        dialog.initOwner(owner);
        dialog.setTitle(text(title));
        dialog.setHeaderText(null);
        dialog.getDialogPane().setNodeOrientation(dashboard.getEffectiveNodeOrientation());
        if (owner.getScene() != null) dialog.getDialogPane().getStylesheets().setAll(owner.getScene().getStylesheets());
    }
}