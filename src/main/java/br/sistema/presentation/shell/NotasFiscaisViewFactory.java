package br.sistema.presentation.shell;

import br.sistema.presentation.fiscal.NotasFiscaisController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;

public final class NotasFiscaisViewFactory {

    private static NotasFiscaisController activeController;

    private NotasFiscaisViewFactory() {
    }

    public static Parent create() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    NotasFiscaisViewFactory.class.getResource("/fxml/notas-fiscais.fxml"));
            Parent root = loader.load();
            NotasFiscaisController controller = loader.getController();
            activeController = controller;
            controller.refresh();
            return root;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load notas-fiscais.fxml", e);
        }
    }

    public static Refreshable activeRefreshable() {
        return activeController;
    }
}
