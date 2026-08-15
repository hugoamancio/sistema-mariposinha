package br.sistema.presentation.produto;

import br.sistema.domain.model.produto.Produto;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppModal;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;

import java.io.IOException;

public final class ProdutoFormDialog {

    private ProdutoFormDialog() {
    }

    public static void showNovo(Window owner, Runnable onSaved) {
        show(owner, "Novo produto", null, onSaved);
    }

    public static void showEditar(Window owner, ProdutoRow row, Runnable onSaved) {
        Produto produto = UiContext.get().produtoService().buscarPorId(row.id());
        show(owner, "Editar produto", produto, onSaved);
    }

    private static void show(Window owner, String title, Produto produto, Runnable onSaved) {
        try {
            FXMLLoader loader = new FXMLLoader(ProdutoFormDialog.class.getResource("/fxml/produto-form.fxml"));
            Parent root = loader.load();
            ProdutoFormController controller = loader.getController();
            Runnable afterSave = () -> {
                dismiss(owner);
                onSaved.run();
            };
            if (produto == null) {
                controller.prepararNovo(afterSave, () -> {
                    dismiss(owner);
                    return true;
                });
            } else {
                controller.prepararEdicao(produto, afterSave, () -> {
                    dismiss(owner);
                    return true;
                });
            }
            StackPane host = ProdutoUiSupport.modalHost(owner.getScene());
            AppModal.show(host, title, root, null);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load produto-form.fxml", e);
        }
    }

    private static void dismiss(Window owner) {
        StackPane host = ProdutoUiSupport.modalHost(owner.getScene());
        host.getChildren().removeIf(n -> n.getStyleClass().contains("app-modal-overlay"));
    }
}
