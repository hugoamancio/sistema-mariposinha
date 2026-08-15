package br.sistema.domain.model.configuracao;

import java.time.Instant;

public record Configuracao(
        Long id,
        String chave,
        String valor,
        String descricao,
        Instant atualizadoEm
) {
}
