package br.sistema.presentation.shell;

import br.sistema.presentation.devolucao.DevolucoesController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;

public final class DevolucoesViewFactory {

    private static DevolucoesController activeController;

    private DevolucoesViewFactory() {
    }

    public static Parent create() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    DevolucoesViewFactory.class.getResource("/fxml/devolucoes.fxml"));
            Parent root = loader.load();
            activeController = loader.getController();
            return root;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load devolucoes.fxml", e);
        }
    }

    public static Refreshable activeRefreshable() {
        return activeController;
    }
}
