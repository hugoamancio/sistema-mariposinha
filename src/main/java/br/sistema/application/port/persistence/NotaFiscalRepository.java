package br.sistema.application.port.persistence;

import br.sistema.domain.model.fiscal.NotaFiscal;

import java.util.List;
import java.util.Optional;

public interface NotaFiscalRepository {

    Optional<NotaFiscal> findByVendaId(Long vendaId);

    Optional<NotaFiscal> findById(Long id);

    NotaFiscal save(NotaFiscal nota);

    long proximoNumero();

    List<NotaFiscal> listarRecentes(int limite);
}
