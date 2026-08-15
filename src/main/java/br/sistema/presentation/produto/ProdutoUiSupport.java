package br.sistema.presentation.produto;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;

final class ProdutoUiSupport {

    private ProdutoUiSupport() {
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
