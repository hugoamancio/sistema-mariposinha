package br.sistema.presentation.shell;

import br.sistema.presentation.configuracao.ConfiguracoesController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;

public final class ConfiguracoesViewFactory {

    private static ConfiguracoesController activeController;

    private ConfiguracoesViewFactory() {
    }

    public static Parent create() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    ConfiguracoesViewFactory.class.getResource("/fxml/configuracoes.fxml"));
            Parent root = loader.load();
            activeController = loader.getController();
            activeController.refresh();
            return root;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load configuracoes.fxml", e);
        }
    }

    public static Refreshable activeRefreshable() {
        return activeController;
    }
}
