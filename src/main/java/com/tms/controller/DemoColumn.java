package com.tms.controller;

import com.tms.config.Database;
import com.tms.util.UiLanguage;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.function.ToIntFunction;

final class DemoColumn {
    private DemoColumn() {}

    static <T> void refresh(TableView<T> table, String entity, ToIntFunction<T> id) throws SQLException {
        var tracked = new HashSet<Integer>();
        try (var query = Database.getConnection().prepareStatement("SELECT record_id FROM demo_records WHERE entity=?")) {
            query.setString(1, entity);
            try (var result = query.executeQuery()) {
                while (result.next()) tracked.add(result.getInt(1));
            }
        }
        TableColumn<T, String> column = column(table);
        column.setVisible(!tracked.isEmpty());
        column.setCellValueFactory(row -> UiLanguage.binding(tracked.contains(id.applyAsInt(row.getValue())) ? "Démo" : ""));
    }

    @SuppressWarnings("unchecked")
    private static <T> TableColumn<T, String> column(TableView<T> table) {
        for (var column : table.getColumns()) {
            if ("demoRecord".equals(column.getId())) return (TableColumn<T, String>) column;
        }
        var column = new TableColumn<T, String>();
        column.setId("demoRecord");
        column.textProperty().bind(UiLanguage.binding("Démo"));
        column.setPrefWidth(62);
        table.getColumns().add(0, column);
        return column;
    }
}