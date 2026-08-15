package br.sistema.presentation.shell;

import br.sistema.presentation.estoque.EstoqueController;
import br.sistema.presentation.estoque.EstoqueMovimentoDialog;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;

import java.io.IOException;

public final class EstoqueViewFactory {

    private static EstoqueController activeController;

    private EstoqueViewFactory() {
    }

    public static Parent create() {
        try {
            FXMLLoader loader = new FXMLLoader(EstoqueViewFactory.class.getResource("/fxml/estoque.fxml"));
            Parent root = loader.load();
            EstoqueController controller = loader.getController();
            activeController = controller;
            controller.setOnMovimentar(row -> {
                Scene scene = root.getScene();
                if (scene != null) {
                    EstoqueMovimentoDialog.show(row, scene.getWindow(), controller::refresh);
                }
            });
            return root;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load estoque.fxml", e);
        }
    }

    public static Refreshable activeRefreshable() {
        return activeController;
    }
}
