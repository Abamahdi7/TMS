package com.tms.controller;

import com.tms.dao.DemoDAO;
import com.tms.model.Role;
import com.tms.util.Session;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import static com.tms.util.UiLanguage.text;

public final class DemoDialog {
    private static final String TITLE = "Données de démonstration";
    private DemoDialog() {}

    public static void welcome(Window owner, Runnable refreshed) {
        if (!Session.isLoggedIn() || !Session.getUser().hasRole(Role.ADMIN)) return;
        try {
            if (!new DemoDAO().claimWelcome()) return;
        } catch (Exception error) {
            message(owner, Alert.AlertType.ERROR, "Impossible de lire les paramètres de démonstration.");
            return;
        }
        ButtonType generate = new ButtonType(text("Générer les données de démonstration"), ButtonBar.ButtonData.OK_DONE);
        ButtonType empty = new ButtonType(text("Commencer avec une base vide"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert welcome = new Alert(Alert.AlertType.CONFIRMATION,
                text("Souhaitez-vous générer des données de démonstration pour découvrir et tester les fonctionnalités de l’application ?"),
                generate, empty);
        configure(welcome, owner, "Bienvenue dans TMS (Beta)");
        if (welcome.showAndWait().orElse(empty) == generate) run(owner, DemoDAO.Action.GENERATE, refreshed);
    }

    public static void manage(Window owner, Runnable refreshed) {
        Session.requireRole(Role.ADMIN);
        ButtonType generate = new ButtonType(text("Générer les données de démonstration"), ButtonBar.ButtonData.OTHER);
        ButtonType delete = new ButtonType(text("Supprimer la démonstration"), ButtonBar.ButtonData.OTHER);
        ButtonType regenerate = new ButtonType(text("Régénérer la démonstration"), ButtonBar.ButtonData.OTHER);
        ButtonType close = new ButtonType(text("Fermer"), ButtonBar.ButtonData.CANCEL_CLOSE);
        var menu = new Alert(Alert.AlertType.NONE,
                text("Les opérations concernent uniquement les enregistrements générés par la démonstration."),
                generate, delete, regenerate, close);
        configure(menu, owner, TITLE);
        ButtonType choice = menu.showAndWait().orElse(close);
        if (choice == generate) run(owner, DemoDAO.Action.GENERATE, refreshed);
        if (choice == delete || choice == regenerate) {
            ButtonType confirm = new ButtonType(text("Confirmer"), ButtonBar.ButtonData.OK_DONE);
            ButtonType cancel = new ButtonType(text("Annuler"), ButtonBar.ButtonData.CANCEL_CLOSE);
            var confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                    text(choice == delete ? "Supprimer définitivement tous les enregistrements de démonstration ?"
                            : "Remplacer tous les enregistrements de démonstration par un nouveau jeu ?"), confirm, cancel);
            configure(confirmation, owner, TITLE);
            ((Button) confirmation.getDialogPane().lookupButton(confirm)).setDefaultButton(false);
            ((Button) confirmation.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
            if (confirmation.showAndWait().orElse(cancel) == confirm) {
                run(owner, choice == delete ? DemoDAO.Action.DELETE : DemoDAO.Action.REGENERATE, refreshed);
            }
        }
    }

    private static void run(Window owner, DemoDAO.Action action, Runnable refreshed) {
        Session.requireRole(Role.ADMIN);
        int actor = Session.getUser().getId();
        Dialog<Void> progress = new Dialog<>();
        configure(progress, owner, TITLE);
        VBox content = new VBox(10, new ProgressIndicator(), new Label(text("Traitement des données de démonstration…")));
        content.setPadding(new Insets(10));
        progress.getDialogPane().setContent(content);
        ButtonType hidden = new ButtonType("", ButtonBar.ButtonData.CANCEL_CLOSE);
        progress.getDialogPane().getButtonTypes().add(hidden);
        var button = progress.getDialogPane().lookupButton(hidden);
        button.setVisible(false);
        button.setManaged(false);
        progress.setOnCloseRequest(event -> event.consume());

        Task<Void> task = new Task<>() {
            @Override protected Void call() throws Exception {
                new DemoDAO().apply(action, actor);
                return null;
            }
        };
        task.setOnSucceeded(event -> {
            progress.setOnCloseRequest(null);
            progress.close();
            if (Session.isLoggedIn()) refreshed.run();
            message(owner, Alert.AlertType.INFORMATION, "Opération terminée.");
        });
        task.setOnFailed(event -> {
            progress.setOnCloseRequest(null);
            progress.close();
            String reason = task.getException().getMessage();
            message(owner, Alert.AlertType.ERROR, reason != null && reason.startsWith("Des données réelles")
                    ? reason : "L’opération a échoué. Aucune modification n’a été appliquée.");
        });
        progress.show();
        Thread worker = new Thread(task, "tms-demo");
        worker.setDaemon(true);
        worker.start();
    }

    private static void message(Window owner, Alert.AlertType type, String body) {
        var dialog = new Alert(type, text(body));
        configure(dialog, owner, TITLE);
        dialog.showAndWait();
    }

    private static void configure(Dialog<?> dialog, Window owner, String title) {
        dialog.initOwner(owner);
        dialog.setTitle(text(title));
        dialog.setHeaderText(null);
        if (owner.getScene() != null) dialog.getDialogPane().setNodeOrientation(owner.getScene().getRoot().getEffectiveNodeOrientation());
    }
}