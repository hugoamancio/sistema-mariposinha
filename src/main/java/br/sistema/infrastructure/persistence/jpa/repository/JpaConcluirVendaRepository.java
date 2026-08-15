package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.ConcluirVendaPort;
import br.sistema.domain.model.estoque.Estoque;
import br.sistema.domain.model.estoque.EstoqueRegras;
import br.sistema.domain.model.estoque.Movimentacao;
import br.sistema.domain.model.estoque.TipoMovimentacao;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.venda.Venda;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.EstoqueEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.EstoqueMapper;
import br.sistema.infrastructure.persistence.jpa.mapper.ProdutoMapper;
import br.sistema.infrastructure.persistence.jpa.mapper.VendaMapper;
import jakarta.persistence.EntityManager;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class JpaConcluirVendaRepository extends JpaRepositorySupport implements ConcluirVendaPort {

    private final JpaUnitOfWork unitOfWork;
    private final JpaMovimentacaoRepository movimentacaoRepository;
    private final JpaEstoqueRepository estoqueRepository;

    public JpaConcluirVendaRepository(
            EntityManagerFactoryProvider emfProvider,
            JpaUnitOfWork unitOfWork,
            JpaMovimentacaoRepository movimentacaoRepository,
            JpaEstoqueRepository estoqueRepository
    ) {
        super(emfProvider);
        this.unitOfWork = unitOfWork;
        this.movimentacaoRepository = movimentacaoRepository;
        this.estoqueRepository = estoqueRepository;
    }

    @Override
    public Venda concluir(Venda vendaAbertaComPagamentos, List<ItemBaixaEstoque> itens) {
        return unitOfWork.executeInTransaction(em -> {
            UsuarioEntity usuario = em.getReference(UsuarioEntity.class, vendaAbertaComPagamentos.usuarioId());
            Map<Long, ProdutoEntity> produtos = new HashMap<>();
            for (var item : vendaAbertaComPagamentos.itens()) {
                produtos.put(item.produtoId(), em.getReference(ProdutoEntity.class, item.produtoId()));
            }
            VendaEntity entity = VendaMapper.toEntity(vendaAbertaComPagamentos, usuario, produtos);
            if (entity.getId() == null) {
                em.persist(entity);
            } else {
                entity = em.merge(entity);
            }
            em.flush();

            for (ItemBaixaEstoque item : itens) {
                baixarEstoque(em, item);
            }
            em.flush();
            entity.getItens().size();
            entity.getPagamentos().size();
            return VendaMapper.toDomain(entity);
        });
    }

    private void baixarEstoque(EntityManager em, ItemBaixaEstoque item) {
        EstoqueRegras.validarQuantidadeMovimento(item.quantidade());
        EstoqueEntity estoqueEntity = em.createQuery(
                        "SELECT e FROM EstoqueEntity e WHERE e.produto.id = :produtoId",
                        EstoqueEntity.class)
                .setParameter("produtoId", item.produtoId())
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Estoque não encontrado: " + item.produtoId()));

        ProdutoEntity produtoEntity = estoqueEntity.getProduto();
        Estoque estoque = EstoqueMapper.toDomain(estoqueEntity);
        Produto produto = ProdutoMapper.toDomain(produtoEntity);

        int novaQuantidade = EstoqueRegras.calcularSaldoApos(
                estoque.quantidade(), TipoMovimentacao.SAIDA, item.quantidade());
        Instant now = Instant.now();

        Estoque estoqueAtualizado = new Estoque(
                estoque.id(),
                item.produtoId(),
                novaQuantidade,
                estoque.quantidadeMinima(),
                now
        );
        Produto produtoSync = produtoComQuantidade(produto, novaQuantidade, now);
        Movimentacao movimentacao = new Movimentacao(
                null,
                item.produtoId(),
                TipoMovimentacao.SAIDA,
                item.quantidade(),
                item.usuarioId(),
                Optional.of(item.vendaId()),
                "Saída automática venda",
                now
        );

        estoqueRepository.saveInTransaction(em, estoqueAtualizado);
        movimentacaoRepository.saveInTransaction(em, movimentacao);
        em.merge(ProdutoMapper.toEntity(produtoSync));
        em.flush();
    }

    private static Produto produtoComQuantidade(Produto produto, int quantidade, Instant atualizadoEm) {
        return new Produto(
                produto.id(),
                produto.nome(),
                produto.codigo(),
                produto.codigoBarras(),
                produto.categoria(),
                produto.marca(),
                produto.cor(),
                produto.tamanho(),
                quantidade,
                produto.precoCusto(),
                produto.precoVenda(),
                produto.margemLucro(),
                produto.descricao(),
                produto.status(),
                produto.imagemPath(),
                produto.identificadorEtiqueta(),
                produto.criadoEm(),
                atualizadoEm
        );
    }
}
