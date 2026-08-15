package br.sistema.presentation.etiqueta;

import br.sistema.domain.model.etiqueta.Etiqueta;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public record EtiquetaRow(
        Long id,
        String codigo,          // código interno da etiqueta (mantido para impressão/PDF)
        String produtoCodigo,   // código do produto (exibido na tela)
        Long produtoId,
        String geradaEmTexto,
        String impressaEmTexto,
        Etiqueta etiqueta
) {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    public static EtiquetaRow from(Etiqueta etiqueta, String produtoCodigo) {
        return new EtiquetaRow(
                etiqueta.id(),
                etiqueta.codigo(),
                produtoCodigo == null || produtoCodigo.isBlank() ? "—" : produtoCodigo,
                etiqueta.produtoId().orElse(null),
                FMT.format(etiqueta.geradaEm()),
                etiqueta.impressaEm().map(FMT::format).orElse("-"),
                etiqueta
        );
    }
}
