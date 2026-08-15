package br.sistema.application.port.impressao;

/**
 * Generates barcode images for label printing.
 */
public interface CodigoBarrasPort {

    byte[] gerarCode128Png(String conteudo, int larguraPx, int alturaPx);
}
