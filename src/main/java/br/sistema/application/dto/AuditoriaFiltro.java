package br.sistema.application.dto;

import java.time.LocalDate;
import java.util.Optional;

public record AuditoriaFiltro(
        Optional<LocalDate> inicio,
        Optional<LocalDate> fim,
        Optional<String> acao,
        Optional<Long> usuarioId
) {
    public AuditoriaFiltro {
        inicio = inicio == null ? Optional.empty() : inicio;
        fim = fim == null ? Optional.empty() : fim;
        acao = acao == null ? Optional.empty() : acao;
        usuarioId = usuarioId == null ? Optional.empty() : usuarioId;
    }

    public static AuditoriaFiltro vazio() {
        return new AuditoriaFiltro(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }
}
