package br.sistema.presentation.etiqueta;

import br.sistema.domain.model.etiqueta.Etiqueta;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public record EtiquetaRow(
        Long id,
        String codigo,
        Long produtoId,
        String geradaEmTexto,
        String impressaEmTexto,
        Etiqueta etiqueta
) {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    public static EtiquetaRow from(Etiqueta etiqueta) {
        return new EtiquetaRow(
                etiqueta.id(),
                etiqueta.codigo(),
                etiqueta.produtoId().orElse(null),
                FMT.format(etiqueta.geradaEm()),
                etiqueta.impressaEm().map(FMT::format).orElse("-"),
                etiqueta
        );
    }
}
