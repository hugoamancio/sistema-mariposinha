package br.sistema.presentation.estoque;

import br.sistema.presentation.component.AppModal;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;

import java.io.IOException;

public final class EstoqueMovimentoDialog {

    private EstoqueMovimentoDialog() {
    }

    public static void show(EstoqueRow row, Window owner, Runnable onSuccess) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    EstoqueMovimentoDialog.class.getResource("/fxml/estoque-movimento.fxml"));
            Parent root = loader.load();
            EstoqueMovimentoController controller = loader.getController();
            StackPane host = EstoqueUiSupport.modalHost(owner.getScene());
            Runnable dismiss = () -> host.getChildren().removeIf(n -> n.getStyleClass().contains("app-modal-overlay"));
            controller.preparar(row, () -> {
                dismiss.run();
                onSuccess.run();
            }, () -> {
                dismiss.run();
                return true;
            });
            AppModal.show(host, "Movimentação de estoque", root, null, true);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load estoque-movimento.fxml", e);
        }
    }
}
