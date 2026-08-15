package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.dto.CategoriaResumo;
import br.sistema.application.dto.PagamentoFormaResumo;
import br.sistema.application.dto.ProdutoRankingLinha;
import br.sistema.application.dto.VendaResumoLinha;
import br.sistema.application.port.persistence.DashboardRepository;
import br.sistema.application.port.persistence.VendaAgregadaLinha;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

public final class JpaDashboardRepository extends JpaRepositorySupport implements DashboardRepository {

    public JpaDashboardRepository(EntityManagerFactoryProvider emfProvider) {
        super(emfProvider);
    }

    @Override
    public BigDecimal somarFaturamento(Instant inicio, Instant fim) {
        return withEntityManager(em -> {
            BigDecimal sum = em.createQuery(
                            "SELECT COALESCE(SUM(v.total), 0) FROM VendaEntity v "
                                    + "WHERE v.status = :status AND v.concluidaEm IS NOT NULL "
                                    + "AND v.concluidaEm >= :inicio AND v.concluidaEm < :fim",
                            BigDecimal.class)
                    .setParameter("status", StatusVenda.CONCLUIDA)
                    .setParameter("inicio", inicio)
                    .setParameter("fim", fim)
                    .getSingleResult();
            return sum.setScale(2, RoundingMode.HALF_UP);
        });
    }

    @Override
    public long contarVendas(Instant inicio, Instant fim) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT COUNT(v) FROM VendaEntity v "
                                + "WHERE v.status = :status AND v.concluidaEm IS NOT NULL "
                                + "AND v.concluidaEm >= :inicio AND v.concluidaEm < :fim",
                        Long.class)
                .setParameter("status", StatusVenda.CONCLUIDA)
                .setParameter("inicio", inicio)
                .setParameter("fim", fim)
                .getSingleResult());
    }

    @Override
    public BigDecimal calcularTicketMedio(Instant inicio, Instant fim) {
        long count = contarVendas(inicio, fim);
        if (count == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal total = somarFaturamento(inicio, fim);
        return total.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    @Override
    public List<ProdutoRankingLinha> topProdutosPorQuantidade(int limite, Instant inicio, Instant fim) {
        return withEntityManager(em -> {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = em.createQuery(
                            "SELECT i.produto.id, i.produto.nome, SUM(i.quantidade), SUM(i.totalLinha) "
                                    + "FROM ItemVendaEntity i JOIN i.venda v "
                                    + "WHERE v.status = :status AND v.concluidaEm IS NOT NULL "
                                    + "AND v.concluidaEm >= :inicio AND v.concluidaEm < :fim "
                                    + "GROUP BY i.produto.id, i.produto.nome "
                                    + "ORDER BY SUM(i.quantidade) DESC",
                            Object[].class)
                    .setParameter("status", StatusVenda.CONCLUIDA)
                    .setParameter("inicio", inicio)
                    .setParameter("fim", fim)
                    .setMaxResults(limite)
                    .getResultList();
            return rows.stream()
                    .map(r -> new ProdutoRankingLinha(
                            ((Number) r[0]).longValue(),
                            (String) r[1],
                            ((Number) r[2]).longValue(),
                            ((BigDecimal) r[3]).setScale(2, RoundingMode.HALF_UP)))
                    .toList();
        });
    }

    @Override
    public List<VendaResumoLinha> ultimasVendas(int limite) {
        return withEntityManager(em -> {
            List<VendaEntity> vendas = em.createQuery(
                            "SELECT v FROM VendaEntity v "
                                    + "WHERE v.status = :status AND v.concluidaEm IS NOT NULL "
                                    + "ORDER BY v.concluidaEm DESC",
                            VendaEntity.class)
                    .setParameter("status", StatusVenda.CONCLUIDA)
                    .setMaxResults(limite)
                    .getResultList();
            return vendas.stream()
                    .map(v -> new VendaResumoLinha(
                            v.getId(),
                            v.getNumero(),
                            v.getTotal().setScale(2, RoundingMode.HALF_UP),
                            v.getConcluidaEm(),
                            v.getUsuario().getNome()))
                    .toList();
        });
    }

    @Override
    public long contarUsuariosComVendaNoPeriodo(Instant inicio, Instant fim) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT COUNT(DISTINCT v.usuario.id) FROM VendaEntity v "
                                + "WHERE v.status = :status AND v.concluidaEm IS NOT NULL "
                                + "AND v.concluidaEm >= :inicio AND v.concluidaEm < :fim",
                        Long.class)
                .setParameter("status", StatusVenda.CONCLUIDA)
                .setParameter("inicio", inicio)
                .setParameter("fim", fim)
                .getSingleResult());
    }

    @Override
    public List<VendaAgregadaLinha> listarVendasDoPeriodo(Instant inicio, Instant fim) {
        return withEntityManager(em -> {
            List<Object[]> rows = em.createQuery(
                            "SELECT v.concluidaEm, v.total, COALESCE(SUM(i.quantidade), 0) "
                                    + "FROM VendaEntity v LEFT JOIN v.itens i "
                                    + "WHERE v.status = :status AND v.concluidaEm IS NOT NULL "
                                    + "AND v.concluidaEm >= :inicio AND v.concluidaEm < :fim "
                                    + "GROUP BY v.id, v.concluidaEm, v.total "
                                    + "ORDER BY v.concluidaEm",
                            Object[].class)
                    .setParameter("status", StatusVenda.CONCLUIDA)
                    .setParameter("inicio", inicio)
                    .setParameter("fim", fim)
                    .getResultList();
            return rows.stream()
                    .map(r -> new VendaAgregadaLinha(
                            (Instant) r[0],
                            ((BigDecimal) r[1]).setScale(2, RoundingMode.HALF_UP),
                            ((Number) r[2]).longValue()))
                    .toList();
        });
    }

    @Override
    public List<ProdutoRankingLinha> topProdutosPorValor(int limite, Instant inicio, Instant fim) {
        return withEntityManager(em -> {
            List<Object[]> rows = em.createQuery(
                            "SELECT i.produto.id, i.produto.nome, SUM(i.quantidade), SUM(i.totalLinha) "
                                    + "FROM ItemVendaEntity i JOIN i.venda v "
                                    + "WHERE v.status = :status AND v.concluidaEm IS NOT NULL "
                                    + "AND v.concluidaEm >= :inicio AND v.concluidaEm < :fim "
                                    + "GROUP BY i.produto.id, i.produto.nome "
                                    + "ORDER BY SUM(i.totalLinha) DESC",
                            Object[].class)
                    .setParameter("status", StatusVenda.CONCLUIDA)
                    .setParameter("inicio", inicio)
                    .setParameter("fim", fim)
                    .setMaxResults(limite)
                    .getResultList();
            return rows.stream()
                    .map(r -> new ProdutoRankingLinha(
                            ((Number) r[0]).longValue(),
                            (String) r[1],
                            ((Number) r[2]).longValue(),
                            ((BigDecimal) r[3]).setScale(2, RoundingMode.HALF_UP)))
                    .toList();
        });
    }

    @Override
    public List<VendaResumoLinha> ultimasVendasDoPeriodo(int limite, Instant inicio, Instant fim) {
        return withEntityManager(em -> {
            List<VendaEntity> vendas = em.createQuery(
                            "SELECT v FROM VendaEntity v "
                                    + "WHERE v.status = :status AND v.concluidaEm IS NOT NULL "
                                    + "AND v.concluidaEm >= :inicio AND v.concluidaEm < :fim "
                                    + "ORDER BY v.concluidaEm DESC",
                            VendaEntity.class)
                    .setParameter("status", StatusVenda.CONCLUIDA)
                    .setParameter("inicio", inicio)
                    .setParameter("fim", fim)
                    .setMaxResults(limite)
                    .getResultList();
            return vendas.stream()
                    .map(v -> new VendaResumoLinha(
                            v.getId(),
                            v.getNumero(),
                            v.getTotal().setScale(2, RoundingMode.HALF_UP),
                            v.getConcluidaEm(),
                            v.getUsuario().getNome()))
                    .toList();
        });
    }

    @Override
    public List<CategoriaResumo> categoriasMaisVendidas(int limite, Instant inicio, Instant fim) {
        return withEntityManager(em -> {
            List<Object[]> rows = em.createQuery(
                            "SELECT i.produto.categoria, SUM(i.quantidade), SUM(i.totalLinha) "
                                    + "FROM ItemVendaEntity i JOIN i.venda v "
                                    + "WHERE v.status = :status AND v.concluidaEm IS NOT NULL "
                                    + "AND v.concluidaEm >= :inicio AND v.concluidaEm < :fim "
                                    + "GROUP BY i.produto.categoria "
                                    + "ORDER BY SUM(i.quantidade) DESC",
                            Object[].class)
                    .setParameter("status", StatusVenda.CONCLUIDA)
                    .setParameter("inicio", inicio)
                    .setParameter("fim", fim)
                    .setMaxResults(limite)
                    .getResultList();
            return rows.stream()
                    .map(r -> new CategoriaResumo(
                            r[0] != null ? (String) r[0] : "Sem categoria",
                            ((Number) r[1]).longValue(),
                            ((BigDecimal) r[2]).setScale(2, RoundingMode.HALF_UP)))
                    .toList();
        });
    }

    @Override
    public List<PagamentoFormaResumo> resumoPagamentosPorForma(Instant inicio, Instant fim) {
        return withEntityManager(em -> {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = em.createQuery(
                            "SELECT p.forma, SUM(p.valor), COUNT(p) FROM PagamentoEntity p JOIN p.venda v "
                                    + "WHERE v.status = :status AND v.concluidaEm IS NOT NULL "
                                    + "AND v.concluidaEm >= :inicio AND v.concluidaEm < :fim "
                                    + "GROUP BY p.forma ORDER BY SUM(p.valor) DESC",
                            Object[].class)
                    .setParameter("status", StatusVenda.CONCLUIDA)
                    .setParameter("inicio", inicio)
                    .setParameter("fim", fim)
                    .getResultList();
            return rows.stream()
                    .map(r -> new PagamentoFormaResumo(
                            r[0].toString(),
                            ((BigDecimal) r[1]).setScale(2, RoundingMode.HALF_UP),
                            ((Number) r[2]).longValue()))
                    .toList();
        });
    }
}
