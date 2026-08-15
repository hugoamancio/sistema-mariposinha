package br.sistema.presentation.component;

import javafx.scene.control.Label;

public class AppLabel extends Label {

    public AppLabel() {
        super();
    }

    public AppLabel(String text) {
        super(text);
    }

    public static AppLabel title(String text) {
        AppLabel label = new AppLabel(text);
        label.getStyleClass().add("app-label-title");
        return label;
    }

    public static AppLabel muted(String text) {
        AppLabel label = new AppLabel(text);
        label.getStyleClass().add("app-label-muted");
        return label;
    }

    public static AppLabel error(String text) {
        AppLabel label = new AppLabel(text);
        label.getStyleClass().add("app-label-error");
        return label;
    }

    public void showError(String message) {
        setText(message);
        getStyleClass().removeAll("app-label-title", "app-label-muted");
        if (!getStyleClass().contains("app-label-error")) {
            getStyleClass().add("app-label-error");
        }
        setManaged(true);
        setVisible(true);
    }

    public void clearError() {
        setText("");
        setManaged(false);
        setVisible(false);
    }
}
