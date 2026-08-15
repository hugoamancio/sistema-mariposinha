package br.sistema.presentation.component;

import javafx.scene.control.Button;

public class AppButton extends Button {

    public enum Variant {
        PRIMARY("app-button-primary"),
        SECONDARY("app-button-secondary"),
        DANGER("app-button-danger");

        private final String styleClass;

        Variant(String styleClass) {
            this.styleClass = styleClass;
        }
    }

    public AppButton() {
        this("", Variant.PRIMARY);
    }

    public AppButton(String text, Variant variant) {
        super(text);
        getStyleClass().addAll("app-button", variant.styleClass);
    }

    public void setLarge(boolean large) {
        if (large) {
            if (!getStyleClass().contains("app-button-large")) {
                getStyleClass().add("app-button-large");
            }
        } else {
            getStyleClass().remove("app-button-large");
        }
    }
}
