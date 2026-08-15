package br.sistema.presentation.shell;

import br.sistema.presentation.auditoria.AuditoriaController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;

public final class AuditoriaViewFactory {

    private static AuditoriaController activeController;

    private AuditoriaViewFactory() {
    }

    public static Parent create() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    AuditoriaViewFactory.class.getResource("/fxml/auditoria.fxml"));
            Parent root = loader.load();
            activeController = loader.getController();
            activeController.refresh();
            return root;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load auditoria.fxml", e);
        }
    }

    public static Refreshable activeRefreshable() {
        return activeController;
    }
}
