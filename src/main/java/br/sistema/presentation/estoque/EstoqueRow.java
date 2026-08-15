package br.sistema.presentation.estoque;

import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.domain.model.estoque.EstoqueRegras;

public record EstoqueRow(
        long produtoId,
        String codigo,
        String nome,
        String categoria,
        int quantidade,
        int quantidadeMinima,
        StatusAlerta statusAlerta,
        String alertaLabel
) {
    public enum StatusAlerta {
        OK,
        BAIXO,
        ZERADO
    }

    public static EstoqueRow from(EstoqueResumo resumo) {
        StatusAlerta alerta;
        if (EstoqueRegras.ehSemEstoque(resumo.quantidade())) {
            alerta = StatusAlerta.ZERADO;
        } else if (EstoqueRegras.ehEstoqueBaixo(resumo.quantidade(), resumo.quantidadeMinima())) {
            alerta = StatusAlerta.BAIXO;
        } else {
            alerta = StatusAlerta.OK;
        }
        String label = switch (alerta) {
            case ZERADO -> "Sem estoque";
            case BAIXO -> "Estoque baixo";
            case OK -> "OK";
        };
        return new EstoqueRow(
                resumo.produtoId(),
                resumo.codigoProduto(),
                resumo.nomeProduto(),
                resumo.categoria(),
                resumo.quantidade(),
                resumo.quantidadeMinima(),
                alerta,
                label
        );
    }
}
