package br.sistema.presentation.component;

import javafx.scene.Node;
import javafx.scene.layout.VBox;

public class AppCard extends VBox {

    private final VBox headerBox = new VBox();

    public AppCard() {
        getStyleClass().add("app-card");
        headerBox.getStyleClass().add("app-card-header");
        getChildren().add(headerBox);
    }

    public void setTitle(String title) {
        headerBox.getChildren().clear();
        if (title != null && !title.isBlank()) {
            headerBox.getChildren().add(AppLabel.title(title));
        }
    }

    public void setContent(Node content) {
        if (getChildren().size() > 1) {
            getChildren().remove(1, getChildren().size());
        }
        if (content != null) {
            getChildren().add(content);
        }
    }
}
