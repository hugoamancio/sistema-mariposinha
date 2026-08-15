package br.sistema.application.port.persistence;

import br.sistema.domain.model.etiqueta.Etiqueta;

import java.util.List;
import java.util.Optional;

public interface EtiquetaRepository {

    Optional<Etiqueta> findById(Long id);

    Optional<Etiqueta> findByCodigo(String codigo);

    boolean existsByCodigo(String codigo);

    Etiqueta save(Etiqueta etiqueta);

    List<Etiqueta> listarPorProduto(Long produtoId, int limite);

    List<Etiqueta> listarRecentes(int limite);
}
