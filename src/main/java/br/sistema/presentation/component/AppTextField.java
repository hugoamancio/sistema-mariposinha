package br.sistema.presentation.component;

import javafx.scene.control.TextField;

public class AppTextField extends TextField {

    public AppTextField() {
        getStyleClass().add("app-field");
    }

    public AppTextField(String promptText) {
        this();
        setPromptText(promptText);
    }
}
