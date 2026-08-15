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

import java.time.Instant;

@Entity
@Table(name = "etiqueta")
public class EtiquetaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "produto_id")
    private ProdutoEntity produto;

    @Column(nullable = false, length = 80, unique = true)
    private String codigo;

    @Column(name = "gerada_em", nullable = false)
    private Instant geradaEm;

    @Column(name = "impressa_em")
    private Instant impressaEm;

    public EtiquetaEntity() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public ProdutoEntity getProduto() {
        return produto;
    }

    public void setProduto(ProdutoEntity produto) {
        this.produto = produto;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public Instant getGeradaEm() {
        return geradaEm;
    }

    public void setGeradaEm(Instant geradaEm) {
        this.geradaEm = geradaEm;
    }

    public Instant getImpressaEm() {
        return impressaEm;
    }

    public void setImpressaEm(Instant impressaEm) {
        this.impressaEm = impressaEm;
    }
}
