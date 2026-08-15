package br.sistema.presentation.theme;

import javafx.scene.Scene;

import java.util.Objects;

/**
 * Loads global SDD §4.8 dark theme stylesheets onto a scene.
 */
public final class Theme {

    private Theme() {
    }

    public static void applyTo(Scene scene) {
        Objects.requireNonNull(scene, "scene");
        scene.getStylesheets().addAll(
                resource("/styles/theme.css"),
                resource("/styles/base.css"),
                resource("/styles/components.css")
        );
    }

    private static String resource(String path) {
        var url = Theme.class.getResource(path);
        if (url == null) {
            throw new IllegalStateException("Missing stylesheet: " + path);
        }
        return url.toExternalForm();
    }
}
