package br.sistema.infrastructure.impressao;

import br.sistema.application.port.fiscal.NotaFiscalImpressaoPort;
import br.sistema.domain.model.fiscal.NotaFiscal;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

public final class JavaFxNotaFiscalImpressaoAdapter implements NotaFiscalImpressaoPort {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private final double labelWidthMm;
    private final boolean showDialog;

    public JavaFxNotaFiscalImpressaoAdapter(double labelWidthMm, boolean showDialog) {
        this.labelWidthMm = labelWidthMm;
        this.showDialog = showDialog;
    }

    @Override
    public void imprimir(NotaFiscal nota, Optional<String> xmlPath) {
        VBox box = new VBox(4);
        box.setAlignment(Pos.TOP_LEFT);
        box.setPadding(new Insets(8));
        box.getChildren().addAll(
                new Label("NOTA FISCAL"),
                new Label("Número: " + nota.numero()),
                new Label("Série: " + nota.serie()),
                new Label("Chave: " + nota.chaveAcesso().orElse("-")),
                new Label("Venda: " + nota.vendaId()),
                new Label("Emitida: " + nota.emitidaEm().map(FMT::format).orElse("-")),
                new Label("XML: " + xmlPath.orElse("-"))
        );
        JavaFxPrintSupport.imprimirNode(box, labelWidthMm, showDialog);
    }
}
