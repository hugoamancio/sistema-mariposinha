package br.sistema.presentation.component;

import javafx.scene.control.PasswordField;

public class AppPasswordField extends PasswordField {

    public AppPasswordField() {
        getStyleClass().add("app-field");
    }

    public AppPasswordField(String promptText) {
        this();
        setPromptText(promptText);
    }
}
