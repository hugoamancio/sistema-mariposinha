package br.sistema.presentation.shell;

import br.sistema.presentation.venda.PdvController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;

public final class VendasViewFactory {

    private static PdvController activeController;

    private VendasViewFactory() {
    }

    public static Parent create() {
        try {
            FXMLLoader loader = new FXMLLoader(VendasViewFactory.class.getResource("/fxml/pdv.fxml"));
            Parent root = loader.load();
            activeController = loader.getController();
            return root;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load pdv.fxml", e);
        }
    }

    public static Refreshable activeRefreshable() {
        return activeController;
    }
}
