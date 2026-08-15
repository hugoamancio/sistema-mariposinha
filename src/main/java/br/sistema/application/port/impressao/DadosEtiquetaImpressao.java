package br.sistema.application.port.impressao;

import java.math.BigDecimal;

/**
 * Data prepared by {@link br.sistema.application.service.EtiquetaService} for physical label print.
 * UI or infrastructure invokes {@link EtiquetaImpressaoPort} then registers completion on the service.
 */
public record DadosEtiquetaImpressao(
        Long etiquetaId,
        String codigoEtiqueta,
        String nomeProduto,
        String codigoProduto,
        BigDecimal precoVenda,
        byte[] barcodePng
) {
}
