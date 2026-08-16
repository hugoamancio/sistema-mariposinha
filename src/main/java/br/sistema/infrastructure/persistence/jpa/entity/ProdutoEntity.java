package br.sistema.infrastructure.persistence.jpa.entity;

import br.sistema.domain.model.produto.StatusProduto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "produto")
public class ProdutoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String nome;

    @Column(nullable = false, length = 50, unique = true)
    private String codigo;

    @Column(name = "codigo_barras", length = 50, unique = true)
    private String codigoBarras;

    @Column(length = 80)
    private String categoria;

    @Column(length = 80)
    private String marca;

    @Column(length = 40)
    private String cor;

    @Column(length = 40)
    private String tamanho;

    @Column(nullable = false)
    private int quantidade;

    @Column(name = "preco_custo", nullable = false, precision = 19, scale = 4)
    private BigDecimal precoCusto;

    @Column(name = "preco_venda", nullable = false, precision = 19, scale = 4)
    private BigDecimal precoVenda;

    @Column(name = "margem_lucro", precision = 8, scale = 4)
    private BigDecimal margemLucro;

    @Column(columnDefinition = "TEXT")
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusProduto status;

    @Column(name = "imagem_path", columnDefinition = "TEXT")
    private String imagemPath;

    @Column(name = "identificador_etiqueta", length = 80)
    private String identificadorEtiqueta;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    // Classificação fiscal (V5). Nulável: produto cadastrado antes da
    // integração fiscal continua vendável; a ausência só bloqueia a nota.
    @Column(length = 8)
    private String ncm;

    @Column(length = 7)
    private String cest;

    @Column(length = 4)
    private String cfop;

    @Column(name = "unidade_comercial", length = 6)
    private String unidadeComercial;

    @Column(name = "origem_mercadoria", nullable = false)
    private int origemMercadoria;

    @Column(name = "cst_icms", length = 4)
    private String cstIcms;

    @Column(name = "cst_pis", length = 2)
    private String cstPis;

    @Column(name = "cst_cofins", length = 2)
    private String cstCofins;

    @Column(length = 14)
    private String gtin;

    // Garantia em dias, contada da conclusão da venda (V6). Nulo = sem garantia.
    @Column(name = "garantia_dias")
    private Integer garantiaDias;

    public ProdutoEntity() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getCodigoBarras() {
        return codigoBarras;
    }

    public void setCodigoBarras(String codigoBarras) {
        this.codigoBarras = codigoBarras;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public String getMarca() {
        return marca;
    }

    public void setMarca(String marca) {
        this.marca = marca;
    }

    public String getCor() {
        return cor;
    }

    public void setCor(String cor) {
        this.cor = cor;
    }

    public String getTamanho() {
        return tamanho;
    }

    public void setTamanho(String tamanho) {
        this.tamanho = tamanho;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(int quantidade) {
        this.quantidade = quantidade;
    }

    public BigDecimal getPrecoCusto() {
        return precoCusto;
    }

    public void setPrecoCusto(BigDecimal precoCusto) {
        this.precoCusto = precoCusto;
    }

    public BigDecimal getPrecoVenda() {
        return precoVenda;
    }

    public void setPrecoVenda(BigDecimal precoVenda) {
        this.precoVenda = precoVenda;
    }

    public BigDecimal getMargemLucro() {
        return margemLucro;
    }

    public void setMargemLucro(BigDecimal margemLucro) {
        this.margemLucro = margemLucro;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public StatusProduto getStatus() {
        return status;
    }

    public void setStatus(StatusProduto status) {
        this.status = status;
    }

    public String getImagemPath() {
        return imagemPath;
    }

    public void setImagemPath(String imagemPath) {
        this.imagemPath = imagemPath;
    }

    public String getIdentificadorEtiqueta() {
        return identificadorEtiqueta;
    }

    public void setIdentificadorEtiqueta(String identificadorEtiqueta) {
        this.identificadorEtiqueta = identificadorEtiqueta;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(Instant criadoEm) {
        this.criadoEm = criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    public void setAtualizadoEm(Instant atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }

    public String getNcm() {
        return ncm;
    }

    public void setNcm(String ncm) {
        this.ncm = ncm;
    }

    public String getCest() {
        return cest;
    }

    public void setCest(String cest) {
        this.cest = cest;
    }

    public String getCfop() {
        return cfop;
    }

    public void setCfop(String cfop) {
        this.cfop = cfop;
    }

    public String getUnidadeComercial() {
        return unidadeComercial;
    }

    public void setUnidadeComercial(String unidadeComercial) {
        this.unidadeComercial = unidadeComercial;
    }

    public int getOrigemMercadoria() {
        return origemMercadoria;
    }

    public void setOrigemMercadoria(int origemMercadoria) {
        this.origemMercadoria = origemMercadoria;
    }

    public String getCstIcms() {
        return cstIcms;
    }

    public void setCstIcms(String cstIcms) {
        this.cstIcms = cstIcms;
    }

    public String getCstPis() {
        return cstPis;
    }

    public void setCstPis(String cstPis) {
        this.cstPis = cstPis;
    }

    public String getCstCofins() {
        return cstCofins;
    }

    public void setCstCofins(String cstCofins) {
        this.cstCofins = cstCofins;
    }

    public String getGtin() {
        return gtin;
    }

    public void setGtin(String gtin) {
        this.gtin = gtin;
    }

    public Integer getGarantiaDias() {
        return garantiaDias;
    }

    public void setGarantiaDias(Integer garantiaDias) {
        this.garantiaDias = garantiaDias;
    }
}
