package br.sistema.application.port.persistence;

import br.sistema.domain.model.estoque.Estoque;
import br.sistema.domain.model.estoque.Movimentacao;
import br.sistema.domain.model.produto.Produto;

import java.util.List;
import java.util.Optional;

public interface EstoqueRepository {

    Optional<Estoque> findByProdutoId(long produtoId);

    Estoque save(Estoque estoque);

    /**
     * Persists stock row, movement log, and product quantity in a single ACID transaction.
     */
    Estoque persistirAlteracaoCompleta(Estoque estoque, Movimentacao movimentacao, Produto produtoSync);

    List<EstoqueResumo> listarTodosOrdenadosPorProdutoNome();

    List<EstoqueResumo> listarEstoqueBaixo();

    List<EstoqueResumo> listarSemEstoque();

    List<EstoqueResumo> pesquisar(String termo);

    boolean existsByProdutoId(long produtoId);
}
