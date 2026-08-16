package br.sistema.infrastructure.impressao;

import br.sistema.application.port.impressao.CodigoBarrasPort;
import br.sistema.domain.model.etiqueta.EtiquetaRegras;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;

import java.io.ByteArrayOutputStream;
import java.util.EnumMap;
import java.util.Map;

public final class ZxingCodigoBarrasAdapter implements CodigoBarrasPort {

    private static final int DEFAULT_WIDTH = 600;
    private static final int DEFAULT_HEIGHT = 160;
    /**
     * Zona de silêncio (quiet zone), em módulos, ao redor do código. Sem isto o
     * leitor não consegue isolar o código do que estiver ao lado — é a principal
     * causa de "não lê". Code128 pede no mínimo 10 módulos; usamos uma margem
     * folgada para funcionar bem com leitores de celular (ex.: Code to PC).
     */
    private static final int QUIET_ZONE = 12;

    @Override
    public byte[] gerarCode128Png(String conteudo, int larguraPx, int alturaPx) {
        EtiquetaRegras.validarConteudoCodigoBarras(conteudo);
        int w = larguraPx > 0 ? larguraPx : DEFAULT_WIDTH;
        int h = alturaPx > 0 ? alturaPx : DEFAULT_HEIGHT;
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.MARGIN, QUIET_ZONE);
            BitMatrix matrix = new MultiFormatWriter().encode(conteudo, BarcodeFormat.CODE_128, w, h, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalArgumentException("Falha ao gerar código de barras: " + e.getMessage(), e);
        }
    }
}
