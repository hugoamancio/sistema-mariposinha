package br.sistema.infrastructure.impressao;

import br.sistema.application.port.impressao.CodigoBarrasPort;
import br.sistema.domain.model.etiqueta.EtiquetaRegras;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;

import java.io.ByteArrayOutputStream;

public final class ZxingCodigoBarrasAdapter implements CodigoBarrasPort {

    private static final int DEFAULT_WIDTH = 240;
    private static final int DEFAULT_HEIGHT = 80;

    @Override
    public byte[] gerarCode128Png(String conteudo, int larguraPx, int alturaPx) {
        EtiquetaRegras.validarConteudoCodigoBarras(conteudo);
        int w = larguraPx > 0 ? larguraPx : DEFAULT_WIDTH;
        int h = alturaPx > 0 ? alturaPx : DEFAULT_HEIGHT;
        try {
            BitMatrix matrix = new MultiFormatWriter().encode(conteudo, BarcodeFormat.CODE_128, w, h);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalArgumentException("Falha ao gerar código de barras: " + e.getMessage(), e);
        }
    }
}
