package br.sistema.presentation.theme;

import javafx.scene.Scene;
import javafx.scene.text.Font;

import java.io.InputStream;
import java.util.List;
import java.util.Objects;

/**
 * Carrega o design system (tokens + base + componentes) e a tipografia Inter.
 *
 * <p>A identidade visual segue os princípios do Apple Human Interface Guidelines
 * (tema claro): tipografia forte, muito espaço em branco, cantos arredondados
 * consistentes, bordas sutis e sombras extremamente suaves.
 */
public final class Theme {

    /** Famílias registradas: "Inter", "Inter Medium", "Inter SemiBold". */
    private static final List<String> FONT_RESOURCES = List.of(
            "/fonts/Inter-Regular.ttf",
            "/fonts/Inter-Medium.ttf",
            "/fonts/Inter-SemiBold.ttf",
            "/fonts/Inter-Bold.ttf"
    );

    private static volatile boolean fontsLoaded;

    private Theme() {
    }

    public static void applyTo(Scene scene) {
        Objects.requireNonNull(scene, "scene");
        loadFonts();
        scene.getStylesheets().addAll(
                resource("/styles/theme.css"),
                resource("/styles/base.css"),
                resource("/styles/components.css")
        );
    }

    /** Registra a família Inter no toolkit JavaFX (idempotente). */
    public static synchronized void loadFonts() {
        if (fontsLoaded) {
            return;
        }
        for (String path : FONT_RESOURCES) {
            try (InputStream in = Theme.class.getResourceAsStream(path)) {
                if (in != null) {
                    Font.loadFont(in, 12);
                }
            } catch (Exception ignored) {
                // Fonte é aprimoramento progressivo; sem ela usa-se a fonte do sistema.
            }
        }
        fontsLoaded = true;
    }

    /** Aplica o design system a um DialogPane (Alert/confirmação) para manter a
     *  aparência consistente com o resto do app. */
    public static void applyToDialog(javafx.scene.control.DialogPane pane) {
        if (pane == null) {
            return;
        }
        loadFonts();
        pane.getStylesheets().addAll(
                resource("/styles/theme.css"),
                resource("/styles/base.css"),
                resource("/styles/components.css")
        );
        if (!pane.getStyleClass().contains("app-dialog")) {
            pane.getStyleClass().add("app-dialog");
        }
    }

    private static String resource(String path) {
        var url = Theme.class.getResource(path);
        if (url == null) {
            throw new IllegalStateException("Missing stylesheet: " + path);
        }
        return url.toExternalForm();
    }
}
