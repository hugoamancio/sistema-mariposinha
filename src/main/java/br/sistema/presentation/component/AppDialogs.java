package br.sistema.presentation.component;

import br.sistema.presentation.theme.Theme;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;

import java.util.Optional;

/**
 * Diálogos padronizados do app (confirmação/informação), já com o design system
 * aplicado e botões com rótulos claros. Evita o visual "cru" do Alert nativo.
 */
public final class AppDialogs {

    private AppDialogs() {
    }

    /**
     * Confirmação com dois botões claros. Retorna {@code true} se o usuário
     * confirmou (botão de confirmação), {@code false} se cancelou/fechou.
     */
    public static boolean confirmar(String titulo, String cabecalho, String mensagem,
                                    String textoConfirmar, String textoCancelar) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(titulo);
        alert.setHeaderText(cabecalho);
        alert.setContentText(mensagem);

        ButtonType confirmar = new ButtonType(textoConfirmar, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelar = new ButtonType(textoCancelar, ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(cancelar, confirmar);

        Theme.applyToDialog(alert.getDialogPane());
        // Realça o botão de confirmação como ação primária.
        alert.getDialogPane().lookupButton(confirmar).getStyleClass().add("app-button-primary");

        Optional<ButtonType> escolha = alert.showAndWait();
        return escolha.isPresent() && escolha.get() == confirmar;
    }

    /** Informação simples, estilizada. */
    public static void informar(String titulo, String cabecalho, String mensagem) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(titulo);
        alert.setHeaderText(cabecalho);
        alert.setContentText(mensagem);
        Theme.applyToDialog(alert.getDialogPane());
        alert.showAndWait();
    }
}
