package br.sistema.presentation.estoque;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;

final class EstoqueUiSupport {

    private EstoqueUiSupport() {
    }

    static StackPane modalHost(Scene scene) {
        Parent root = scene.getRoot();
        if (root instanceof StackPane stackPane) {
            return stackPane;
        }
        StackPane host = new StackPane(root);
        scene.setRoot(host);
        return host;
    }
}
