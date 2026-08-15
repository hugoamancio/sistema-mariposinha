package br.sistema.presentation.shell;

import br.sistema.presentation.etiqueta.EtiquetasController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;

public final class EtiquetasViewFactory {

    private static EtiquetasController activeController;

    private EtiquetasViewFactory() {
    }

    public static Parent create() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    EtiquetasViewFactory.class.getResource("/fxml/etiquetas.fxml"));
            Parent root = loader.load();
            EtiquetasController controller = loader.getController();
            activeController = controller;
            controller.refresh();
            return root;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load etiquetas.fxml", e);
        }
    }

    public static Refreshable activeRefreshable() {
        return activeController;
    }
}
