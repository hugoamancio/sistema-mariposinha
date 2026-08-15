package br.sistema.application.port.persistence;

import br.sistema.domain.model.venda.Venda;

import java.util.List;

public interface ConcluirVendaPort {

    record ItemBaixaEstoque(long produtoId, int quantidade, long vendaId, long usuarioId) {
    }

    Venda concluir(Venda vendaAbertaComPagamentos, List<ItemBaixaEstoque> itens);
}
