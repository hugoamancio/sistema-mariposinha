package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.CmvRepository;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Agregações de custo em JPQL — mesmo caminho do {@code JpaDashboardRepository},
 * para que os parâmetros {@link Instant} sejam convertidos pelo Hibernate no
 * mesmo formato de texto em que ele grava os timestamps (date_class=text).
 * SQL nativo aqui obrigaria a reproduzir esse formato à mão.
 */
public final class JpaCmvRepository extends JpaRepositorySupport implements CmvRepository {

    public JpaCmvRepository(EntityManagerFactoryProvider emfProvider) {
        super(emfProvider);
    }

    @Override
    public BigDecimal cmvPeriodo(Instant inicio, Instant fim) {
        return withEntityManager(em -> {
            BigDecimal vendido = decimal(em.createQuery(
                            "SELECT COALESCE(SUM(i.quantidade * p.precoCusto), 0) "
                                    + "FROM ItemVendaEntity i JOIN i.venda v JOIN i.produto p "
                                    + "WHERE v.status = :status "
                                    + "AND v.concluidaEm >= :inicio AND v.concluidaEm < :fim "
                                    + "AND p.precoCusto > 0")
                    .setParameter("status", StatusVenda.CONCLUIDA)
                    .setParameter("inicio", inicio)
                    .setParameter("fim", fim)
                    .getSingleResult());

            // Devolução tira a mercadoria do "vendido": o custo dela não pode
            // continuar contado como custo de venda do período.
            BigDecimal devolvido = decimal(em.createQuery(
                            "SELECT COALESCE(SUM(i.quantidade * p.precoCusto), 0) "
                                    + "FROM ItemDevolucaoEntity i JOIN i.devolucao d, ProdutoEntity p "
                                    + "WHERE p.id = i.produtoId "
                                    + "AND d.criadoEm >= :inicio AND d.criadoEm < :fim "
                                    + "AND p.precoCusto > 0")
                    .setParameter("inicio", inicio)
                    .setParameter("fim", fim)
                    .getSingleResult());

            return vendido.subtract(devolvido);
        });
    }

    @Override
    public BigDecimal valorEstoqueACusto() {
        return withEntityManager(em -> decimal(em.createQuery(
                        "SELECT COALESCE(SUM(e.quantidade * p.precoCusto), 0) "
                                + "FROM EstoqueEntity e JOIN e.produto p "
                                + "WHERE p.precoCusto > 0 AND p.status = :ativo")
                .setParameter("ativo", StatusProduto.ATIVO)
                .getSingleResult()));
    }

    @Override
    public long contarProdutosAtivosSemCusto() {
        return withEntityManager(em -> em.createQuery(
                        "SELECT COUNT(p) FROM ProdutoEntity p "
                                + "WHERE p.status = :ativo AND p.precoCusto <= 0", Long.class)
                .setParameter("ativo", StatusProduto.ATIVO)
                .getSingleResult());
    }

    @Override
    public long contarProdutosAtivosComCusto() {
        return withEntityManager(em -> em.createQuery(
                        "SELECT COUNT(p) FROM ProdutoEntity p "
                                + "WHERE p.status = :ativo AND p.precoCusto > 0", Long.class)
                .setParameter("ativo", StatusProduto.ATIVO)
                .getSingleResult());
    }

    private static BigDecimal decimal(Object raw) {
        if (raw == null) {
            return BigDecimal.ZERO;
        }
        if (raw instanceof BigDecimal decimal) {
            return decimal;
        }
        return new BigDecimal(raw.toString());
    }
}
