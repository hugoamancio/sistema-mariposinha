package br.sistema.presentation.venda;

import br.sistema.presentation.component.AppModal;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;

import java.io.IOException;
import java.util.function.Consumer;

public final class PdvBuscaDialog {

    private PdvBuscaDialog() {
    }

    public static void show(Window owner, Consumer<Long> onSelect) {
        try {
            FXMLLoader loader = new FXMLLoader(PdvBuscaDialog.class.getResource("/fxml/pdv-busca.fxml"));
            Parent root = loader.load();
            PdvBuscaDialogController controller = loader.getController();
            StackPane host = PdvUiSupport.modalHost(owner.getScene());
            Runnable dismiss = () -> host.getChildren().removeIf(n -> n.getStyleClass().contains("app-modal-overlay"));
            controller.preparar(() -> {
                PdvBuscaRow row = controller.selectedRow();
                if (row != null && row.vendavel()) {
                    dismiss.run();
                    onSelect.accept(row.id());
                }
            }, () -> {
                dismiss.run();
                return true;
            });
            AppModal.show(host, "Buscar produto", root, null);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load pdv-busca.fxml", e);
        }
    }
}
