package br.sistema.infrastructure.impressao;

import br.sistema.application.port.impressao.DadosEtiquetaImpressao;
import br.sistema.application.port.impressao.EtiquetaImpressaoPort;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;

import java.io.ByteArrayInputStream;
import java.text.NumberFormat;
import java.util.Locale;

public final class JavaFxEtiquetaImpressaoAdapter implements EtiquetaImpressaoPort {

    private final double labelWidthMm;
    private final boolean showDialog;

    public JavaFxEtiquetaImpressaoAdapter(double labelWidthMm, boolean showDialog) {
        this.labelWidthMm = labelWidthMm;
        this.showDialog = showDialog;
    }

    @Override
    public void imprimir(DadosEtiquetaImpressao dados) {
        VBox box = new VBox(6);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(8));
        box.getChildren().add(new Label(dados.nomeProduto()));
        box.getChildren().add(new Label(dados.codigoProduto()));
        NumberFormat brl = NumberFormat.getCurrencyInstance(new Locale("pt", "BR"));
        box.getChildren().add(new Label(brl.format(dados.precoVenda())));
        if (dados.barcodePng() != null && dados.barcodePng().length > 0) {
            ImageView imageView = new ImageView(new Image(new ByteArrayInputStream(dados.barcodePng())));
            imageView.setFitWidth(200);
            imageView.setPreserveRatio(true);
            box.getChildren().add(imageView);
        }
        JavaFxPrintSupport.imprimirNode(box, labelWidthMm, showDialog);
    }
}
