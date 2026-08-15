package br.sistema.infrastructure.impressao;

import br.sistema.application.port.impressao.DadosEtiquetaImpressao;
import br.sistema.application.port.impressao.EtiquetaImpressaoPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LoggingEtiquetaImpressaoAdapter implements EtiquetaImpressaoPort {

    private static final Logger log = LoggerFactory.getLogger(LoggingEtiquetaImpressaoAdapter.class);

    @Override
    public void imprimir(DadosEtiquetaImpressao dados) {
        log.info(
                "Impressão etiqueta (stub): id={} codigo={} produto={} pngBytes={}",
                dados.etiquetaId(),
                dados.codigoEtiqueta(),
                dados.nomeProduto(),
                dados.barcodePng() != null ? dados.barcodePng().length : 0);
    }
}
