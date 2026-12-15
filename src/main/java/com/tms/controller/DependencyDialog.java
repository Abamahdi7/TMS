package com.tms.controller;

import com.tms.dao.DependencyDAO;
import javafx.scene.Node;
import javafx.scene.control.*;
import static com.tms.util.UiLanguage.text;

final class DependencyDialog {

    private DependencyDialog() {}

    static boolean delete(Node owner, String title, DependencyDAO.Entity entity, int id) throws Exception {
        DependencyDAO dao = new DependencyDAO();
        DependencyDAO.Plan plan = dao.inspect(entity, id);
        if (!plan.hasConsequences()) {
            if (!InlineForm.confirmDeletion(owner, title)) return false;
            dao.delete(plan, false);
            return true;
        }

        ButtonType cancel = new ButtonType(text("Annuler"), ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType confirm = new ButtonType(text("Supprimer quand même"), ButtonBar.ButtonData.OK_DONE);
        Alert dialog = dialog(owner, title, cancel, confirm);
        String details = plan.links().stream()
                .map(link -> text(link.entity().label()) + " #" + link.id() + " — "
                        + text(link.entity() == DependencyDAO.Entity.ASSIGNMENT ? "Affectation retirée" : "Suppression définitive"))
                .collect(java.util.stream.Collectors.joining("\n"));
        TextArea list = new TextArea(details);
        list.setEditable(false);
        list.setPrefRowCount(Math.max(2, Math.min(12, plan.links().size())));
        Label warning = new Label(text("Enregistrements ou liens affectés : %d").formatted(plan.links().size() + 1)
                + "\n" + text("Cette opération est irréversible. Les affectations sont retirées et les autres éléments listés sont supprimés."));
        warning.setWrapText(true);
        dialog.getDialogPane().setContent(new javafx.scene.layout.VBox(10, warning, list));
        if (dialog.showAndWait().orElse(cancel) != confirm) return false;
        if (plan.highImpact()) {
            Alert finalCheck = dialog(owner, text("Confirmer la suppression à fort impact"), cancel, confirm);
            finalCheck.setContentText(text("Des données financières ou historiques peuvent être supprimées définitivement."));
            if (finalCheck.showAndWait().orElse(cancel) != confirm) return false;
        }
        dao.delete(plan, plan.highImpact());
        return true;
    }

    private static Alert dialog(Node owner, String title, ButtonType cancel, ButtonType confirm) {
        var dialog = new Alert(Alert.AlertType.CONFIRMATION, "", cancel, confirm);
        dialog.initOwner(owner.getScene().getWindow());
        dialog.setTitle(text("Enregistrements associés"));
        dialog.setHeaderText(title);
        dialog.getDialogPane().setNodeOrientation(owner.getEffectiveNodeOrientation());
        ((Button) dialog.getDialogPane().lookupButton(confirm)).setDefaultButton(false);
        ((Button) dialog.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
        return dialog;
    }
}