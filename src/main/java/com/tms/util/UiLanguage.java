package com.tms.util;

import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

public final class UiLanguage {
    private static final Preferences PREFERENCES = Preferences.userNodeForPackage(UiLanguage.class);
    private static final StringProperty LANGUAGE = new SimpleStringProperty(PREFERENCES.get("language", "fr"));
    private static final Map<String, String> LANGUAGES = Map.of("Français", "fr", "English", "en", "العربية", "ar");

    private UiLanguage() {}

    public static String text(String french) {
        if (french == null || french.isBlank() || "fr".equals(LANGUAGE.get())) return french;
        var translations = ResourceBundle.getBundle("com.tms.view.Messages", Locale.forLanguageTag(LANGUAGE.get()),
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
        return translations.containsKey(french) ? translations.getString(french) : french;
    }

    public static MenuButton menu(Node root, Node icon, Runnable update) {
        MenuButton menu = new MenuButton("", icon);
        menu.setId("languageMenu");
        menu.getStyleClass().add("icon-menu");
        menu.accessibleTextProperty().bind(binding("Langue"));
        Tooltip tooltip = new Tooltip();
        tooltip.textProperty().bind(binding("Langue"));
        menu.setTooltip(tooltip);

        ToggleGroup selection = new ToggleGroup();
        for (String label : java.util.List.of("Français", "English", "العربية")) {
            String language = LANGUAGES.get(label);
            RadioMenuItem item = new RadioMenuItem(label);
            item.setToggleGroup(selection);
            item.setUserData(language);
            item.setOnAction(event -> {
                selection.selectToggle(item);
                LANGUAGE.set(language);
                PREFERENCES.put("language", language);
                orient(root);
                update.run();
            });
            menu.getItems().add(item);
        }
        menu.setOnShowing(event -> selection.getToggles().stream()
                .filter(item -> LANGUAGE.get().equals(item.getUserData()))
                .findFirst().ifPresent(selection::selectToggle));
        selection.getToggles().stream().filter(item -> LANGUAGE.get().equals(item.getUserData()))
                .findFirst().ifPresent(selection::selectToggle);
        return menu;
    }

    public static void orient(Node root) {
        root.setNodeOrientation("ar".equals(LANGUAGE.get()) ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
    }

    private static void translate(javafx.beans.property.Property<String> property) {
        String french = property.getValue();
        if (!property.isBound() && french != null && !french.isBlank()) {
            property.bind(Bindings.createStringBinding(() -> text(french), LANGUAGE));
        }
    }

    public static void translateTree(Node node) {
        if (node == null) return;
        if (node instanceof Labeled labeled && (!(node instanceof Label) || node.getId() == null)) {
            translate(labeled.textProperty());
        }
        if (node instanceof TextInputControl input) translate(input.promptTextProperty());
        if (node instanceof ComboBoxBase<?> input) translate(input.promptTextProperty());
        if (node instanceof TitledPane pane) translateTree(pane.getContent());
        if (node instanceof ScrollPane pane) translateTree(pane.getContent());
        if (node instanceof SplitPane pane) pane.getItems().forEach(UiLanguage::translateTree);
        if (node instanceof TabPane pane) {
            for (Tab tab : pane.getTabs()) {
                translate(tab.textProperty());
                translateTree(tab.getContent());
            }
        }
        if (node instanceof TableView<?> table) table.getColumns().forEach(UiLanguage::translateColumn);
        if (node instanceof XYChart<?, ?> chart) {
            translate(chart.titleProperty());
            translate(chart.getXAxis().labelProperty());
            translate(chart.getYAxis().labelProperty());
        }
        if (node instanceof javafx.scene.layout.Pane pane) pane.getChildren().forEach(UiLanguage::translateTree);
    }

    public static javafx.beans.binding.StringBinding binding(String french) {
        return Bindings.createStringBinding(() -> text(french), LANGUAGE);
    }

    private static void translateColumn(TableColumn<?, ?> column) {
        translate(column.textProperty());
        column.getColumns().forEach(UiLanguage::translateColumn);
    }
}