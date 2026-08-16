package br.sistema.presentation.component;

import javafx.animation.FadeTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Lightweight modal overlay (presentation-only, no business logic).
 */
public final class AppModal {

    private AppModal() {
    }

    public static void show(StackPane root, String title, Node content, Runnable onClose) {
        show(root, title, content, onClose, false);
    }

    /** Variante larga (para conteúdos horizontais, ex.: movimentação de estoque). */
    public static void show(StackPane root, String title, Node content, Runnable onClose, boolean wide) {
        StackPane overlay = new StackPane();
        overlay.getStyleClass().add("app-modal-overlay");
        overlay.setOpacity(0);

        AppLabel titleLabel = AppLabel.title(title);
        VBox dialog = new VBox(12, titleLabel, content);
        dialog.getStyleClass().add("app-modal");
        if (wide) {
            dialog.getStyleClass().add("app-modal-wide");
        }
        dialog.setAlignment(Pos.CENTER);

        AppButton closeButton = new AppButton("Fechar", AppButton.Variant.SECONDARY);
        closeButton.setOnAction(e -> close(root, overlay, onClose));
        dialog.getChildren().add(closeButton);

        overlay.getChildren().add(dialog);
        StackPane.setAlignment(dialog, Pos.CENTER);
        root.getChildren().add(overlay);

        overlay.setOnMouseClicked(e -> {
            if (e.getTarget() == overlay) {
                close(root, overlay, onClose);
            }
        });
        overlay.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                close(root, overlay, onClose);
            }
        });

        FadeTransition fadeIn = new FadeTransition(Duration.millis(180), overlay);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        fadeIn.play();
    }

    private static void close(StackPane root, StackPane overlay, Runnable onClose) {
        FadeTransition fadeOut = new FadeTransition(Duration.millis(150), overlay);
        fadeOut.setFromValue(overlay.getOpacity());
        fadeOut.setToValue(0);
        fadeOut.setOnFinished(e -> {
            root.getChildren().remove(overlay);
            if (onClose != null) {
                onClose.run();
            }
        });
        fadeOut.play();
    }
}
