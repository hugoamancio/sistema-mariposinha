package br.sistema.infrastructure.persistence.jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "item_devolucao")
public class ItemDevolucaoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "devolucao_id", nullable = false)
    private DevolucaoEntity devolucao;

    @Column(name = "item_venda_id", nullable = false)
    private Long itemVendaId;

    @Column(name = "produto_id", nullable = false)
    private Long produtoId;

    @Column(nullable = false)
    private int quantidade;

    @Column(name = "valor_unitario", nullable = false, precision = 19, scale = 4)
    private BigDecimal valorUnitario;

    @Column(name = "total_linha", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalLinha;

    public ItemDevolucaoEntity() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public DevolucaoEntity getDevolucao() {
        return devolucao;
    }

    public void setDevolucao(DevolucaoEntity devolucao) {
        this.devolucao = devolucao;
    }

    public Long getItemVendaId() {
        return itemVendaId;
    }

    public void setItemVendaId(Long itemVendaId) {
        this.itemVendaId = itemVendaId;
    }

    public Long getProdutoId() {
        return produtoId;
    }

    public void setProdutoId(Long produtoId) {
        this.produtoId = produtoId;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(int quantidade) {
        this.quantidade = quantidade;
    }

    public BigDecimal getValorUnitario() {
        return valorUnitario;
    }

    public void setValorUnitario(BigDecimal valorUnitario) {
        this.valorUnitario = valorUnitario;
    }

    public BigDecimal getTotalLinha() {
        return totalLinha;
    }

    public void setTotalLinha(BigDecimal totalLinha) {
        this.totalLinha = totalLinha;
    }
}
