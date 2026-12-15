package com.tms.controller;

import com.tms.util.UiLanguage;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

final class InlineForm {
    private final Label title;
    private final String creationTitle;
    private final VBox fields;
    private final ToggleButton toggle = new ToggleButton();
    private final Runnable reset;
    private final Button save;

    InlineForm(VBox panel, Label title, Button save, Runnable reset) {
        this.title = title;
        this.creationTitle = title.getText();
        this.save = save;
        this.reset = reset;
        int from = panel.getChildren().indexOf(title) + 1;
        int to = panel.getChildren().indexOf(save);
        List<Node> inputs = List.copyOf(panel.getChildren().subList(from, to));
        panel.getChildren().remove(from, to + 1);
        Button cancel = new Button();
        cancel.textProperty().bind(UiLanguage.binding("Annuler"));
        cancel.setOnAction(event -> close());
        fields = new VBox(8);
        fields.getChildren().setAll(inputs);
        HBox actions = new HBox(8, save, cancel);
        HBox.setHgrow(save, Priority.ALWAYS);
        fields.getChildren().add(actions);
        ScrollPane scroll = new ScrollPane(fields);
        scroll.setFitToWidth(true);
        scroll.setMaxHeight(480);
        scroll.getStyleClass().add("inline-form-scroll");
        VBox.setVgrow(scroll, Priority.SOMETIMES);
        scroll.visibleProperty().bind(toggle.selectedProperty());
        scroll.managedProperty().bind(toggle.selectedProperty());
        toggle.setId(title.getId() + "Toggle");
        toggle.getStyleClass().add("form-toggle");
        toggle.setOnAction(event -> {
            if (!isOpen()) close();
            else show(false);
        });
        panel.getChildren().addAll(from, List.of(toggle, scroll));
        toggle.selectedProperty().addListener((observable, previous, expanded) -> {
            for (var ancestor = panel.getParent(); ancestor != null; ancestor = ancestor.getParent()) {
                if (ancestor instanceof SplitPane split) {
                    split.setDividerPositions(expanded ? 0.64 : 0.73);
                    break;
                }
            }
        });
        decorate(false);
    }

    void show(boolean editing) {
        toggle.setSelected(true);
        decorate(editing);
    }

    void close() {
        reset.run();
        toggle.setSelected(false);
        decorate(false);
    }

    boolean isOpen() {
        return toggle.isSelected();
    }

    private void decorate(boolean editing) {
        title.textProperty().unbind();
        title.textProperty().bind(UiLanguage.binding(editing ? "Modifier la fiche" : creationTitle));
        save.textProperty().unbind();
        save.textProperty().bind(UiLanguage.binding(editing ? "Enregistrer les modifications" : "Enregistrer"));
        toggle.setText(isOpen() ? "−" : "+");
        toggle.accessibleTextProperty().unbind();
        toggle.accessibleTextProperty().bind(UiLanguage.binding(isOpen() ? "Replier le formulaire" : "Ouvrir le formulaire"));
    }

    static boolean confirmDeletion(Node owner, String record) {
        ButtonType confirm = new ButtonType(UiLanguage.text("Confirmer"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(UiLanguage.text("Annuler"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION,
                UiLanguage.text("Supprimer définitivement cet enregistrement ?"), confirm, cancel);
        dialog.setTitle(UiLanguage.text("Supprimer"));
        dialog.setHeaderText(record);
        if (owner.getScene() != null) {
            dialog.initOwner(owner.getScene().getWindow());
            dialog.getDialogPane().setNodeOrientation(owner.getEffectiveNodeOrientation());
        }
        ((Button) dialog.getDialogPane().lookupButton(confirm)).setDefaultButton(false);
        ((Button) dialog.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
        return dialog.showAndWait().orElse(cancel) == confirm;
    }
}