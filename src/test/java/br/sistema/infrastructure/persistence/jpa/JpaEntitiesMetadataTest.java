package br.sistema.infrastructure.persistence.jpa;

import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JpaEntitiesMetadataTest {

    @Test
    void registersAllAnnotatedEntitiesForHibernate() {
        var registry = new StandardServiceRegistryBuilder()
                .applySettings(Map.of(
                        AvailableSettings.DIALECT, "org.hibernate.dialect.H2Dialect",
                        AvailableSettings.HBM2DDL_AUTO, "none"
                ))
                .build();

        MetadataSources sources = new MetadataSources(registry);
        for (Class<?> entityClass : JpaEntities.all()) {
            sources.addAnnotatedClass(entityClass);
        }

        Set<String> entityNames = sources.getMetadataBuilder().build().getEntityBindings().stream()
                .map(binding -> binding.getEntityName())
                .collect(Collectors.toSet());

        // 13 = 11 originais + DevolucaoEntity + ItemDevolucaoEntity (V6).
        assertEquals(13, entityNames.size());
        assertTrue(entityNames.contains(UsuarioEntity.class.getName()));
    }
}
