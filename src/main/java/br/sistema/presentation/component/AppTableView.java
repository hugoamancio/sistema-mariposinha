package br.sistema.presentation.component;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import java.util.function.Function;

public class AppTableView<T> extends TableView<T> {

    public AppTableView() {
        getStyleClass().add("app-table");
        setColumnResizePolicy(CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        setPlaceholder(AppLabel.muted("Nenhum registro"));
    }

    public void configureColumn(
            TableColumn<T, String> column,
            String header,
            Function<T, String> cellValue
    ) {
        column.setText(header);
        column.setCellValueFactory(data -> {
            T row = data.getValue();
            String value = row == null ? "" : cellValue.apply(row);
            return new ReadOnlyStringWrapper(value == null ? "" : value);
        });
        getColumns().add(column);
    }
}
