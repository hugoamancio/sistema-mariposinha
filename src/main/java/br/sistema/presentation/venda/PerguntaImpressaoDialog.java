package br.sistema.presentation.venda;

import br.sistema.presentation.component.AppButton;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * Passo intermediário do fluxo de venda: <b>perguntar</b> antes de imprimir.
 *
 * <p>Aparece depois que a venda já foi salva e o modal de pagamento já saiu da
 * tela. Nada é impresso enquanto o operador não responder — e responder "Não" é
 * uma resposta válida, não um erro.
 *
 * <p>É deliberadamente pequeno: uma pergunta, dois botões. O resumo da venda vem
 * na tela seguinte ({@link VendaConcluidaController}).
 */
final class PerguntaImpressaoDialog {

    private PerguntaImpressaoDialog() {
    }

    /**
     * @param resposta recebe {@code true} para "Sim, imprimir" e {@code false} para
     *                 "Não". O overlay já foi fechado quando a resposta chega, de
     *                 modo que a tela de conclusão nunca se sobrepõe a este modal.
     */
    static void mostrar(StackPane host, String tituloVenda, Consumer<Boolean> resposta) {
        Label titulo = new Label("Imprimir recibo?");
        titulo.getStyleClass().add("venda-pergunta-titulo");

        Label detalhe = new Label(tituloVenda);
        detalhe.getStyleClass().add("venda-pergunta-detalhe");
        detalhe.setWrapText(true);

        AppButton nao = new AppButton("Não", AppButton.Variant.SECONDARY);
        AppButton sim = new AppButton("Sim, imprimir", AppButton.Variant.PRIMARY);
        nao.setMinWidth(120);
        sim.setMinWidth(160);
        sim.setDefaultButton(true);

        HBox acoes = new HBox(10, new Region(), nao, sim);
        acoes.setAlignment(Pos.CENTER_RIGHT);
        HBox.setHgrow(acoes.getChildren().get(0), javafx.scene.layout.Priority.ALWAYS);

        VBox card = new VBox(6, titulo, detalhe, acoes);
        card.getStyleClass().add("venda-pergunta-card");
        VBox.setMargin(acoes, new javafx.geometry.Insets(14, 0, 0, 0));

        Runnable[] fechar = new Runnable[1];
        Consumer<Boolean> responder = escolha -> {
            if (fechar[0] != null) {
                fechar[0].run();
                fechar[0] = null;
                resposta.accept(escolha);
            }
        };
        nao.setOnAction(e -> responder.accept(false));
        sim.setOnAction(e -> responder.accept(true));

        // ESC equivale a "Não": a venda está salva, e o padrão seguro é não imprimir.
        fechar[0] = PdvOverlay.mostrar(host, card, () -> responder.accept(false));
        sim.requestFocus();
    }
}
