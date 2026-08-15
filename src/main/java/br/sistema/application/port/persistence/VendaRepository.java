package br.sistema.application.port.persistence;

import br.sistema.domain.model.venda.Venda;

import java.util.Optional;

public interface VendaRepository {

    Optional<Venda> findById(Long id);

    Venda save(Venda venda);

    /**
     * Next sale number for single-store desktop ({@code MAX(numero)+1}).
     */
    long proximoNumero();

    Optional<Venda> findAbertaPorUsuario(long usuarioId);

    void cancelarAberta(long vendaId);
}
