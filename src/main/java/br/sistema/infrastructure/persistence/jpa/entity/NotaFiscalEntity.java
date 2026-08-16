package br.sistema.infrastructure.persistence.jpa.entity;

import br.sistema.domain.model.fiscal.AmbienteFiscal;
import br.sistema.domain.model.fiscal.StatusNotaFiscal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "nota_fiscal")
public class NotaFiscalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ManyToOne, não OneToOne: uma venda pode acumular várias notas ao longo do
    // tempo (tentativa rejeitada, reemissão após cancelamento). O que continua
    // sendo único é a nota AUTORIZADA por venda, garantido pelo índice parcial
    // ux_nota_fiscal_venda_autorizada (migration V5).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venda_id", nullable = false)
    private VendaEntity venda;

    @Column(nullable = false, length = 20)
    private String numero;

    @Column(length = 10)
    private String serie;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusNotaFiscal status;

    @Column(name = "chave_acesso", length = 44, unique = true)
    private String chaveAcesso;

    @Column(name = "xml_path", columnDefinition = "TEXT")
    private String xmlPath;

    @Column(name = "emitida_em")
    private Instant emitidaEm;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    // Retorno da integração fiscal (V5).
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AmbienteFiscal ambiente;

    @Column(name = "protocolo_autorizacao", length = 30)
    private String protocoloAutorizacao;

    @Column(name = "qr_code", columnDefinition = "TEXT")
    private String qrCode;

    @Column(name = "url_consulta", columnDefinition = "TEXT")
    private String urlConsulta;

    @Column(name = "motivo_rejeicao", columnDefinition = "TEXT")
    private String motivoRejeicao;

    @Column(name = "destinatario_documento", length = 14)
    private String destinatarioDocumento;

    @Column(name = "destinatario_nome", length = 120)
    private String destinatarioNome;

    public NotaFiscalEntity() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public VendaEntity getVenda() {
        return venda;
    }

    public void setVenda(VendaEntity venda) {
        this.venda = venda;
    }

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero;
    }

    public String getSerie() {
        return serie;
    }

    public void setSerie(String serie) {
        this.serie = serie;
    }

    public StatusNotaFiscal getStatus() {
        return status;
    }

    public void setStatus(StatusNotaFiscal status) {
        this.status = status;
    }

    public String getChaveAcesso() {
        return chaveAcesso;
    }

    public void setChaveAcesso(String chaveAcesso) {
        this.chaveAcesso = chaveAcesso;
    }

    public String getXmlPath() {
        return xmlPath;
    }

    public void setXmlPath(String xmlPath) {
        this.xmlPath = xmlPath;
    }

    public Instant getEmitidaEm() {
        return emitidaEm;
    }

    public void setEmitidaEm(Instant emitidaEm) {
        this.emitidaEm = emitidaEm;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(Instant criadoEm) {
        this.criadoEm = criadoEm;
    }

    public AmbienteFiscal getAmbiente() {
        return ambiente;
    }

    public void setAmbiente(AmbienteFiscal ambiente) {
        this.ambiente = ambiente;
    }

    public String getProtocoloAutorizacao() {
        return protocoloAutorizacao;
    }

    public void setProtocoloAutorizacao(String protocoloAutorizacao) {
        this.protocoloAutorizacao = protocoloAutorizacao;
    }

    public String getQrCode() {
        return qrCode;
    }

    public void setQrCode(String qrCode) {
        this.qrCode = qrCode;
    }

    public String getUrlConsulta() {
        return urlConsulta;
    }

    public void setUrlConsulta(String urlConsulta) {
        this.urlConsulta = urlConsulta;
    }

    public String getMotivoRejeicao() {
        return motivoRejeicao;
    }

    public void setMotivoRejeicao(String motivoRejeicao) {
        this.motivoRejeicao = motivoRejeicao;
    }

    public String getDestinatarioDocumento() {
        return destinatarioDocumento;
    }

    public void setDestinatarioDocumento(String destinatarioDocumento) {
        this.destinatarioDocumento = destinatarioDocumento;
    }

    public String getDestinatarioNome() {
        return destinatarioNome;
    }

    public void setDestinatarioNome(String destinatarioNome) {
        this.destinatarioNome = destinatarioNome;
    }
}
