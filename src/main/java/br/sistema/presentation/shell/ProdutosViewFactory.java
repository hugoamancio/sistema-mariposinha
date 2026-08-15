package br.sistema.presentation.shell;

import br.sistema.presentation.produto.ProdutoFormDialog;
import br.sistema.presentation.produto.ProdutoRow;
import br.sistema.presentation.produto.ProdutosController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;

import java.io.IOException;

public final class ProdutosViewFactory {

    private static ProdutosController activeController;

    private ProdutosViewFactory() {
    }

    public static Parent create() {
        try {
            FXMLLoader loader = new FXMLLoader(ProdutosViewFactory.class.getResource("/fxml/produtos.fxml"));
            Parent root = loader.load();
            ProdutosController controller = loader.getController();
            activeController = controller;
            controller.setOnNovo(() -> {
                Scene scene = root.getScene();
                if (scene != null) {
                    ProdutoFormDialog.showNovo(scene.getWindow(), controller::refresh);
                }
            });
            controller.setOnEdit(row -> {
                Scene scene = root.getScene();
                if (scene != null) {
                    ProdutoFormDialog.showEditar(scene.getWindow(), row, controller::refresh);
                }
            });
            return root;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load produtos.fxml", e);
        }
    }

    public static void refreshIfActive() {
        if (activeController != null) {
            activeController.refresh();
        }
    }

    public static Refreshable activeRefreshable() {
        return activeController;
    }
}
