package br.sistema.infrastructure.persistence.jpa;

import br.sistema.infrastructure.persistence.jpa.entity.ConfiguracaoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.DevolucaoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.EstoqueEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ItemDevolucaoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.EtiquetaEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ItemVendaEntity;
import br.sistema.infrastructure.persistence.jpa.entity.LogAuditoriaEntity;
import br.sistema.infrastructure.persistence.jpa.entity.MovimentacaoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.NotaFiscalEntity;
import br.sistema.infrastructure.persistence.jpa.entity.PagamentoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;

/**
 * Explicit JPA entity registration (no Spring Boot auto-scan).
 */
public final class JpaEntities {

    private static final Class<?>[] ALL = {
            UsuarioEntity.class,
            ProdutoEntity.class,
            EstoqueEntity.class,
            VendaEntity.class,
            ItemVendaEntity.class,
            PagamentoEntity.class,
            MovimentacaoEntity.class,
            NotaFiscalEntity.class,
            EtiquetaEntity.class,
            LogAuditoriaEntity.class,
            ConfiguracaoEntity.class,
            DevolucaoEntity.class,
            ItemDevolucaoEntity.class
    };

    private JpaEntities() {
    }

    public static Class<?>[] all() {
        return ALL.clone();
    }
}
