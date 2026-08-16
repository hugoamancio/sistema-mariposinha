package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.ConfiguracaoRepository;
import br.sistema.domain.model.configuracao.Configuracao;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.ConfiguracaoEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.ConfiguracaoMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class JpaConfiguracaoRepository extends JpaRepositorySupport implements ConfiguracaoRepository {

    private final JpaUnitOfWork unitOfWork;

    public JpaConfiguracaoRepository(EntityManagerFactoryProvider emfProvider, JpaUnitOfWork unitOfWork) {
        super(emfProvider);
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Optional<Configuracao> findByChave(String chave) {
        return withEntityManager(em -> buscar(em, chave).map(ConfiguracaoMapper::toDomain));
    }

    @Override
    public Map<String, String> valoresComPrefixo(String prefixo) {
        return withEntityManager(em -> {
            List<ConfiguracaoEntity> encontradas = em.createQuery(
                            "SELECT c FROM ConfiguracaoEntity c WHERE c.chave LIKE :prefixo ORDER BY c.chave",
                            ConfiguracaoEntity.class)
                    .setParameter("prefixo", prefixo + "%")
                    .getResultList();
            Map<String, String> valores = new LinkedHashMap<>();
            for (ConfiguracaoEntity entity : encontradas) {
                valores.put(entity.getChave(), entity.getValor());
            }
            return valores;
        });
    }

    @Override
    public List<Configuracao> listarTodas() {
        return withEntityManager(em -> em.createQuery(
                        "SELECT c FROM ConfiguracaoEntity c ORDER BY c.chave", ConfiguracaoEntity.class)
                .getResultList()
                .stream()
                .map(ConfiguracaoMapper::toDomain)
                .toList());
    }

    @Override
    public Configuracao salvar(String chave, String valor, String descricao) {
        return unitOfWork.executeInTransaction(em -> {
            ConfiguracaoEntity entity = gravar(em, chave, valor, descricao);
            em.flush();
            return ConfiguracaoMapper.toDomain(entity);
        });
    }

    @Override
    public void salvarTodas(Map<String, String> valores) {
        // Uma transação só: gravar o emitente é uma edição atômica. Salvar chave
        // por chave deixaria um cadastro meio antigo, meio novo se algo falhasse
        // no meio — e um emitente inconsistente rejeita nota na SEFAZ.
        unitOfWork.executeInTransaction(em -> {
            valores.forEach((chave, valor) -> gravar(em, chave, valor, null));
            em.flush();
            return null;
        });
    }

    private static ConfiguracaoEntity gravar(
            jakarta.persistence.EntityManager em, String chave, String valor, String descricao) {
        ConfiguracaoEntity entity = buscar(em, chave).orElseGet(() -> {
            ConfiguracaoEntity nova = new ConfiguracaoEntity();
            nova.setChave(chave);
            return nova;
        });
        entity.setValor(valor == null ? "" : valor);
        if (descricao != null) {
            entity.setDescricao(descricao);
        }
        entity.setAtualizadoEm(Instant.now());
        if (entity.getId() == null) {
            em.persist(entity);
        } else {
            em.merge(entity);
        }
        return entity;
    }

    private static Optional<ConfiguracaoEntity> buscar(jakarta.persistence.EntityManager em, String chave) {
        return em.createQuery(
                        "SELECT c FROM ConfiguracaoEntity c WHERE c.chave = :chave", ConfiguracaoEntity.class)
                .setParameter("chave", chave)
                .setMaxResults(1)
                .getResultList()
                .stream()
                .findFirst();
    }
}
