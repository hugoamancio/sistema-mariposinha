package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.DevolucaoRepository;
import br.sistema.domain.model.devolucao.Devolucao;
import br.sistema.domain.model.devolucao.ItemDevolucao;
import br.sistema.domain.model.estoque.Estoque;
import br.sistema.domain.model.estoque.EstoqueRegras;
import br.sistema.domain.model.estoque.Movimentacao;
import br.sistema.domain.model.estoque.TipoMovimentacao;
import br.sistema.domain.model.produto.Produto;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.DevolucaoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.EstoqueEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.DevolucaoMapper;
import br.sistema.infrastructure.persistence.jpa.mapper.EstoqueMapper;
import br.sistema.infrastructure.persistence.jpa.mapper.ProdutoMapper;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Persistência de devoluções, no mesmo padrão transacional do
 * {@link JpaConcluirVendaRepository}: registro e ajuste de estoque são um único
 * commit. A diferença é o sentido — aqui a mercadoria ENTRA.
 */
public final class JpaDevolucaoRepository extends JpaRepositorySupport implements DevolucaoRepository {

    private static final Logger log = LoggerFactory.getLogger(JpaDevolucaoRepository.class);

    private final JpaUnitOfWork unitOfWork;
    private final JpaMovimentacaoRepository movimentacaoRepository;
    private final JpaEstoqueRepository estoqueRepository;

    public JpaDevolucaoRepository(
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
    public Devolucao registrar(Devolucao devolucao) {
        return unitOfWork.executeInTransaction(em -> {
            VendaEntity venda = em.getReference(VendaEntity.class, devolucao.vendaId());
            UsuarioEntity usuario = em.getReference(UsuarioEntity.class, devolucao.usuarioId());
            DevolucaoEntity entity = DevolucaoMapper.toEntity(devolucao, venda, usuario);
            em.persist(entity);
            em.flush();

            for (ItemDevolucao item : devolucao.itens()) {
                devolverAoEstoque(em, item, devolucao);
            }
            em.flush();
            entity.getItens().size();
            log.debug("Devolução registrada id={} venda={} itens={} valor={}",
                    entity.getId(), devolucao.vendaId(), devolucao.itens().size(), devolucao.valorTotal());
            return DevolucaoMapper.toDomain(entity);
        });
    }

    private void devolverAoEstoque(EntityManager em, ItemDevolucao item, Devolucao devolucao) {
        EstoqueRegras.validarQuantidadeMovimento(item.quantidade());
        EstoqueEntity estoqueEntity = em.createQuery(
                        "SELECT e FROM EstoqueEntity e WHERE e.produto.id = :produtoId",
                        EstoqueEntity.class)
                .setParameter("produtoId", item.produtoId())
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Estoque não encontrado: " + item.produtoId()));

        Estoque estoque = EstoqueMapper.toDomain(estoqueEntity);
        Produto produto = ProdutoMapper.toDomain(estoqueEntity.getProduto());

        int novaQuantidade = EstoqueRegras.calcularSaldoApos(
                estoque.quantidade(), TipoMovimentacao.ENTRADA, item.quantidade());
        Instant now = Instant.now();

        Estoque estoqueAtualizado = new Estoque(
                estoque.id(),
                item.produtoId(),
                novaQuantidade,
                estoque.quantidadeMinima(),
                now
        );
        Movimentacao movimentacao = new Movimentacao(
                null,
                item.produtoId(),
                TipoMovimentacao.ENTRADA,
                item.quantidade(),
                devolucao.usuarioId(),
                Optional.of(devolucao.vendaId()),
                devolucao.tipo().rotulo() + " — retorno ao estoque",
                now
        );

        estoqueRepository.saveInTransaction(em, estoqueAtualizado);
        movimentacaoRepository.saveInTransaction(em, movimentacao);
        em.merge(ProdutoMapper.toEntity(produto.comQuantidade(novaQuantidade, now)));
        em.flush();
    }

    @Override
    public List<Devolucao> listarPorVenda(Long vendaId) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT d FROM DevolucaoEntity d WHERE d.venda.id = :vendaId ORDER BY d.criadoEm DESC",
                        DevolucaoEntity.class)
                .setParameter("vendaId", vendaId)
                .getResultList()
                .stream()
                .map(DevolucaoMapper::toDomain)
                .toList());
    }

    @Override
    public List<Devolucao> listarRecentes(int limite) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT d FROM DevolucaoEntity d ORDER BY d.criadoEm DESC",
                        DevolucaoEntity.class)
                .setMaxResults(Math.max(1, limite))
                .getResultList()
                .stream()
                .map(DevolucaoMapper::toDomain)
                .toList());
    }

    @Override
    public Map<Long, Integer> quantidadesDevolvidasPorItem(Long vendaId) {
        return withEntityManager(em -> {
            List<Object[]> linhas = em.createQuery(
                            "SELECT i.itemVendaId, SUM(i.quantidade) FROM ItemDevolucaoEntity i "
                                    + "WHERE i.devolucao.venda.id = :vendaId GROUP BY i.itemVendaId",
                            Object[].class)
                    .setParameter("vendaId", vendaId)
                    .getResultList();
            Map<Long, Integer> porItem = new HashMap<>();
            for (Object[] linha : linhas) {
                porItem.put((Long) linha[0], ((Number) linha[1]).intValue());
            }
            return porItem;
        });
    }

    @Override
    public ResumoDevolucoes resumoPeriodo(Instant inicio, Instant fim) {
        return withEntityManager(em -> {
            Object[] linha = em.createQuery(
                            "SELECT COUNT(DISTINCT d.id), COALESCE(SUM(i.quantidade), 0), "
                                    + "COALESCE(SUM(i.totalLinha), 0) "
                                    + "FROM ItemDevolucaoEntity i JOIN i.devolucao d "
                                    + "WHERE d.criadoEm >= :inicio AND d.criadoEm < :fim",
                            Object[].class)
                    .setParameter("inicio", inicio)
                    .setParameter("fim", fim)
                    .getSingleResult();
            long quantidade = ((Number) linha[0]).longValue();
            long unidades = ((Number) linha[1]).longValue();
            BigDecimal valor = linha[2] instanceof BigDecimal decimal
                    ? decimal
                    : new BigDecimal(linha[2].toString());
            return new ResumoDevolucoes(quantidade, unidades, valor);
        });
    }
}
