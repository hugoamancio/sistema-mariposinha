package br.sistema.presentation.venda;

import javafx.animation.FadeTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/**
 * Camada modal do fluxo de venda.
 *
 * <p>Existe para garantir a regra do PDV: <b>um modal por vez</b>. Cada
 * {@link #mostrar} remove qualquer overlay que ainda esteja na tela antes de
 * abrir o seu, de modo que pagamento → pergunta de impressão → venda concluída
 * se sucedem em vez de se empilharem, mesmo que algum caminho de erro esqueça de
 * fechar o anterior.
 */
final class PdvOverlay {

    private PdvOverlay() {
    }

    /**
     * Abre {@code conteudo} centralizado sobre a tela.
     *
     * @param escape ação do ESC. {@code null} torna o modal obrigatório — é o caso
     *               da pergunta de impressão e da tela de conclusão, que precisam
     *               de uma escolha explícita para deixar o PDV em estado limpo.
     * @return fechador do overlay; idempotente.
     */
    static Runnable mostrar(StackPane host, Node conteudo, Runnable escape) {
        fecharTodos(host);

        StackPane overlay = new StackPane(conteudo);
        overlay.getStyleClass().add("app-modal-overlay");
        overlay.setOpacity(0);
        StackPane.setAlignment(conteudo, Pos.CENTER);
        host.getChildren().add(overlay);

        if (escape != null) {
            overlay.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ESCAPE) {
                    e.consume();
                    escape.run();
                }
            });
        }
        // Clique no fundo não fecha: a venda já foi salva e o operador precisa
        // decidir conscientemente o que fazer em seguida.
        overlay.setOnMouseClicked(e -> e.consume());

        FadeTransition fadeIn = new FadeTransition(Duration.millis(160), overlay);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        fadeIn.play();

        conteudo.requestFocus();
        return () -> host.getChildren().remove(overlay);
    }

    /** Remove todos os overlays modais do host (inclusive os de outras telas). */
    static void fecharTodos(StackPane host) {
        host.getChildren().removeIf(n -> n.getStyleClass().contains("app-modal-overlay"));
    }

    /** Host de modais da cena, criando um StackPane raiz se ainda não houver. */
    static StackPane host(Scene scene) {
        return PdvUiSupport.modalHost(scene);
    }
}
