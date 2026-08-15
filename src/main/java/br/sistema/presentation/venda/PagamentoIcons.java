package br.sistema.presentation.venda;

import br.sistema.domain.model.venda.FormaPagamento;
import javafx.scene.shape.SVGPath;

/**
 * Ícones vetoriais das formas de pagamento, no mesmo estilo da navegação
 * ({@code NavIcons}): traçados Material inline, sem dependência externa e sem
 * emoji — a fonte da interface (Inter) não tem glifos de emoji, então um "💳"
 * dependeria de fallback do sistema e apareceria diferente em cada máquina.
 *
 * <p>A cor vem do CSS (<code>-fx-fill</code> em {@code .vc-forma-icon}).
 */
final class PagamentoIcons {

    private PagamentoIcons() {
    }

    static SVGPath forForma(FormaPagamento forma) {
        return build(pathFor(forma));
    }

    /** Marca de conferido do cabeçalho da tela de conclusão. */
    static SVGPath sucesso() {
        SVGPath svg = build("M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 "
                + "15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z");
        svg.getStyleClass().setAll("vc-success-icon");
        svg.setScaleX(1.55);
        svg.setScaleY(1.55);
        return svg;
    }

    private static SVGPath build(String content) {
        SVGPath svg = new SVGPath();
        svg.setContent(content);
        svg.getStyleClass().add("vc-forma-icon");
        // Traçados desenhados em grade 24×24; reduz para ~17px.
        svg.setScaleX(0.72);
        svg.setScaleY(0.72);
        return svg;
    }

    private static String pathFor(FormaPagamento forma) {
        if (forma == null) {
            return CARTAO;
        }
        return switch (forma) {
            case DINHEIRO -> "M11.8 10.9c-2.27-.59-3-1.2-3-2.15 0-1.09 1.01-1.85 2.7-1.85 1.78 0 2.44.85 "
                    + "2.5 2.1h2.21c-.07-1.72-1.12-3.3-3.21-3.81V3h-3v2.16c-1.94.42-3.5 1.68-3.5 3.61 0 "
                    + "2.31 1.91 3.46 4.7 4.13 2.5.6 3 1.48 3 2.41 0 .69-.49 1.79-2.7 1.79-2.06 0-2.87-.92-2.98-2.1"
                    + "h-2.2c.12 2.19 1.76 3.42 3.68 3.83V21h3v-2.15c1.95-.37 3.5-1.5 3.5-3.55 0-2.84-2.43-3.81-4.7-4.4z";
            // Pix é liquidação instantânea: o raio comunica isso sem imitar a marca.
            case PIX -> "M11 21h-1l1-7H7.5c-.58 0-.57-.32-.38-.66.19-.34.05-.08.07-.12C8.48 10.94 10.42 "
                    + "7.54 13 3h1l-1 7h3.5c.49 0 .56.33.47.51l-.07.15C12.96 17.55 11 21 11 21z";
            case DEBITO, CREDITO -> CARTAO;
            case VALE -> "M20 12c0-1.1.9-2 2-2V6c0-1.1-.9-2-2-2H4c-1.1 0-1.99.9-1.99 2v4c1.1 0 1.99.9 "
                    + "1.99 2s-.89 2-2 2v4c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2v-4c-1.1 0-2-.9-2-2z";
            case MISTO -> "M21 18v1c0 1.1-.9 2-2 2H5c-1.11 0-2-.9-2-2V5c0-1.1.89-2 2-2h14c1.1 0 2 .9 2 "
                    + "2v1h-9c-1.11 0-2 .9-2 2v8c0 1.1.89 2 2 2h9zm-9-2h10V8H12v8zm4-2.5c-.83 0-1.5-.67-1.5-1.5"
                    + "s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5z";
        };
    }

    private static final String CARTAO =
            "M20 4H4c-1.11 0-1.99.89-1.99 2L2 18c0 1.11.89 2 2 2h16c1.11 0 2-.89 2-2V6c0-1.11-.89-2-2-2zm0 "
                    + "14H4v-6h16v6zm0-10H4V6h16v2z";
}
