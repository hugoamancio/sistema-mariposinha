package br.sistema.application.port.persistence;

import br.sistema.domain.model.estoque.Movimentacao;

import java.util.List;

public interface MovimentacaoRepository {

    Movimentacao save(Movimentacao movimentacao);

    List<Movimentacao> listarPorProduto(long produtoId, int limite);

    List<Movimentacao> listarRecentes(int limite);
}
