package br.sistema.application.port.persistence;

import br.sistema.domain.model.produto.Produto;

import java.util.List;
import java.util.Optional;

public interface ProdutoRepository {

    Optional<Produto> findById(Long id);

    Optional<Produto> findByCodigo(String codigo);

    Optional<Produto> findByCodigoBarras(String codigoBarras);

    Produto save(Produto produto);

    List<Produto> findAllAtivos();

    List<Produto> findAllOrdenadosPorNome();

    List<Produto> pesquisar(String termo);

    boolean existsByCodigo(String codigo, Long excluirId);

    boolean existsByCodigoBarras(String codigoBarras, Long excluirId);
}
