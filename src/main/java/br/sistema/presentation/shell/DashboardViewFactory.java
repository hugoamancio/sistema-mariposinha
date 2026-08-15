package br.sistema.presentation.shell;

import br.sistema.presentation.dashboard.DashboardController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;

public final class DashboardViewFactory {

    private static DashboardController activeController;

    private DashboardViewFactory() {
    }

    public static Parent create() {
        if (activeController != null) {
            activeController.shutdown();
        }
        try {
            FXMLLoader loader = new FXMLLoader(
                    DashboardViewFactory.class.getResource("/fxml/dashboard.fxml"));
            Parent root = loader.load();
            DashboardController controller = loader.getController();
            activeController = controller;
            controller.refresh();
            return root;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load dashboard.fxml", e);
        }
    }

    public static Refreshable activeRefreshable() {
        return activeController;
    }
}
