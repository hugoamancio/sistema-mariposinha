package br.sistema.application.service;

import br.sistema.application.auth.SessionContext;
import br.sistema.application.port.persistence.AuditoriaRepository;
import br.sistema.domain.model.auditoria.LogAuditoria;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.Optional;

public final class AuditoriaService {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaService.class);

    public static final String ACAO_LOGIN = "LOGIN";
    public static final String ACAO_LOGOUT = "LOGOUT";
    public static final String ACAO_LOGIN_FALHA = "LOGIN_FALHA";
    public static final String ENTIDADE_USUARIO = "USUARIO";
    public static final String ACAO_PRODUTO_CRIADO = "PRODUTO_CRIADO";
    public static final String ACAO_PRODUTO_ATUALIZADO = "PRODUTO_ATUALIZADO";
    public static final String ACAO_PRODUTO_INATIVADO = "PRODUTO_INATIVADO";
    public static final String ENTIDADE_PRODUTO = "PRODUTO";
    public static final String ACAO_ESTOQUE_ENTRADA = "ESTOQUE_ENTRADA";
    public static final String ACAO_ESTOQUE_SAIDA = "ESTOQUE_SAIDA";
    public static final String ACAO_ESTOQUE_AJUSTE = "ESTOQUE_AJUSTE";
    public static final String ACAO_ESTOQUE_TRANSFERENCIA = "ESTOQUE_TRANSFERENCIA";
    public static final String ACAO_ESTOQUE_INVENTARIO = "ESTOQUE_INVENTARIO";
    public static final String ENTIDADE_ESTOQUE = "ESTOQUE";
    public static final String ACAO_VENDA_INICIADA = "VENDA_INICIADA";
    public static final String ACAO_VENDA_ITEM_ADICIONADO = "VENDA_ITEM_ADICIONADO";
    public static final String ACAO_VENDA_ITEM_REMOVIDO = "VENDA_ITEM_REMOVIDO";
    public static final String ACAO_VENDA_DESCONTO = "VENDA_DESCONTO";
    public static final String ACAO_VENDA_CANCELADA = "VENDA_CANCELADA";
    public static final String ACAO_VENDA_PAGAMENTO = "VENDA_PAGAMENTO";
    public static final String ACAO_VENDA_CONCLUIDA = "VENDA_CONCLUIDA";
    public static final String ACAO_VENDA_DEVOLUCAO = "VENDA_DEVOLUCAO";
    public static final String ENTIDADE_VENDA = "VENDA";
    public static final String ACAO_NOTA_FISCAL_EMITIDA = "NOTA_FISCAL_EMITIDA";
    public static final String ACAO_NOTA_FISCAL_IMPRESSA = "NOTA_FISCAL_IMPRESSA";
    public static final String ACAO_NOTA_FISCAL_REIMPRESSA = "NOTA_FISCAL_REIMPRESSA";
    public static final String ACAO_NOTA_FISCAL_ERRO = "NOTA_FISCAL_ERRO";
    public static final String ACAO_NOTA_FISCAL_CANCELADA = "NOTA_FISCAL_CANCELADA";
    public static final String ACAO_CONFIG_FISCAL_ALTERADA = "CONFIG_FISCAL_ALTERADA";
    public static final String ENTIDADE_NOTA_FISCAL = "NOTA_FISCAL";
    public static final String ACAO_ETIQUETA_GERADA = "ETIQUETA_GERADA";
    public static final String ACAO_ETIQUETA_IMPRESSA = "ETIQUETA_IMPRESSA";
    public static final String ACAO_ETIQUETA_REIMPRESSA = "ETIQUETA_REIMPRESSA";
    public static final String ENTIDADE_ETIQUETA = "ETIQUETA";
    public static final String ACAO_RELATORIO_GERADO = "RELATORIO_GERADO";
    public static final String ENTIDADE_RELATORIO = "RELATORIO";
    public static final String ACAO_BACKUP_MANUAL = "BACKUP_MANUAL";
    public static final String ACAO_BACKUP_AUTOMATICO = "BACKUP_AUTOMATICO";
    public static final String ACAO_BACKUP_FALHA = "BACKUP_FALHA";
    public static final String ACAO_ERRO_SISTEMA = "ERRO_SISTEMA";
    public static final String ENTIDADE_BACKUP = "BACKUP";
    public static final String ENTIDADE_SISTEMA = "SISTEMA";
    public static final String RESULTADO_SUCESSO = "SUCESSO";
    public static final String RESULTADO_FALHA = "FALHA";
    public static final String RESULTADO_INFO = "INFO";

    private final AuditoriaRepository auditoriaRepository;

    public AuditoriaService(AuditoriaRepository auditoriaRepository) {
        this.auditoriaRepository = auditoriaRepository;
    }

    public void registrarLogin(SessionContext session) {
        registrar(new LogAuditoria(
                null,
                Optional.of(session.usuarioId()),
                ACAO_LOGIN,
                ENTIDADE_USUARIO,
                session.usuarioId(),
                RESULTADO_SUCESSO,
                machineName(),
                null,
                Instant.now()
        ));
    }

    public void registrarLogout(Optional<SessionContext> session) {
        if (session.isEmpty()) {
            registrar(new LogAuditoria(
                    null,
                    Optional.empty(),
                    ACAO_LOGOUT,
                    ENTIDADE_USUARIO,
                    null,
                    RESULTADO_INFO,
                    machineName(),
                    "sessao ja encerrada",
                    Instant.now()
            ));
            return;
        }
        SessionContext ctx = session.get();
        registrar(new LogAuditoria(
                null,
                Optional.of(ctx.usuarioId()),
                ACAO_LOGOUT,
                ENTIDADE_USUARIO,
                ctx.usuarioId(),
                RESULTADO_SUCESSO,
                machineName(),
                null,
                Instant.now()
        ));
    }

    public void registrarProdutoCriado(SessionContext session, long produtoId, String codigo) {
        registrar(new LogAuditoria(
                null,
                Optional.of(session.usuarioId()),
                ACAO_PRODUTO_CRIADO,
                ENTIDADE_PRODUTO,
                produtoId,
                RESULTADO_SUCESSO,
                machineName(),
                "codigo=" + codigo,
                Instant.now()
        ));
    }

    public void registrarProdutoAtualizado(SessionContext session, long produtoId, String detalhes) {
        registrar(new LogAuditoria(
                null,
                Optional.of(session.usuarioId()),
                ACAO_PRODUTO_ATUALIZADO,
                ENTIDADE_PRODUTO,
                produtoId,
                RESULTADO_SUCESSO,
                machineName(),
                detalhes,
                Instant.now()
        ));
    }

    public void registrarMovimentacaoEstoque(
            SessionContext session,
            String acao,
            long produtoId,
            int quantidade,
            String detalhes
    ) {
        String detail = "qty=" + quantidade + (detalhes != null && !detalhes.isBlank() ? "; " + detalhes : "");
        registrar(new LogAuditoria(
                null,
                Optional.of(session.usuarioId()),
                acao,
                ENTIDADE_ESTOQUE,
                produtoId,
                RESULTADO_SUCESSO,
                machineName(),
                detail,
                Instant.now()
        ));
    }

    public void registrarVenda(SessionContext session, String acao, long vendaId, String detalhes) {
        registrar(new LogAuditoria(
                null,
                Optional.of(session.usuarioId()),
                acao,
                ENTIDADE_VENDA,
                vendaId,
                RESULTADO_SUCESSO,
                machineName(),
                detalhes,
                Instant.now()
        ));
    }

    public void registrarEtiqueta(SessionContext session, String acao, long etiquetaId, String detalhes) {
        registrar(new LogAuditoria(
                null,
                Optional.of(session.usuarioId()),
                acao,
                ENTIDADE_ETIQUETA,
                etiquetaId,
                RESULTADO_SUCESSO,
                machineName(),
                detalhes,
                Instant.now()
        ));
    }

    public void registrarRelatorio(SessionContext session, String tipo, String detalhes) {
        registrar(new LogAuditoria(
                null,
                Optional.of(session.usuarioId()),
                ACAO_RELATORIO_GERADO,
                ENTIDADE_RELATORIO,
                null,
                RESULTADO_SUCESSO,
                machineName(),
                "tipo=" + tipo + "; " + detalhes,
                Instant.now()
        ));
    }

    public void registrarNotaFiscal(SessionContext session, String acao, long notaId, String detalhes, String resultado) {
        registrar(new LogAuditoria(
                null,
                Optional.of(session.usuarioId()),
                acao,
                ENTIDADE_NOTA_FISCAL,
                notaId,
                resultado,
                machineName(),
                detalhes,
                Instant.now()
        ));
    }

    /**
     * Registra alteração dos dados fiscais do emitente.
     *
     * <p>Rastreável de propósito: quem mudou o CNPJ, o regime tributário ou o
     * ambiente da loja alterou como toda nota subsequente é emitida. Trocar
     * homologação por produção sem deixar registro seria o pior tipo de mudança
     * silenciosa — a partir dali as notas passam a ter efeito jurídico.
     */
    public void registrarConfiguracaoFiscal(SessionContext session, String detalhes) {
        registrar(new LogAuditoria(
                null,
                Optional.of(session.usuarioId()),
                ACAO_CONFIG_FISCAL_ALTERADA,
                ENTIDADE_SISTEMA,
                0L,
                RESULTADO_SUCESSO,
                machineName(),
                detalhes,
                Instant.now()
        ));
    }

    public void registrarProdutoInativado(SessionContext session, long produtoId, String codigo) {
        registrar(new LogAuditoria(
                null,
                Optional.of(session.usuarioId()),
                ACAO_PRODUTO_INATIVADO,
                ENTIDADE_PRODUTO,
                produtoId,
                RESULTADO_SUCESSO,
                machineName(),
                "codigo=" + codigo,
                Instant.now()
        ));
    }

    public void registrarErroSistema(String detalhes) {
        String msg = detalhes == null ? "" : detalhes;
        if (msg.length() > 500) {
            msg = msg.substring(0, 500);
        }
        log.warn("Erro de sistema: {}", msg);
        registrar(new LogAuditoria(
                null,
                Optional.empty(),
                ACAO_ERRO_SISTEMA,
                ENTIDADE_SISTEMA,
                null,
                RESULTADO_FALHA,
                machineName(),
                msg,
                Instant.now()
        ));
    }

    public void registrarBackup(
            Optional<Long> usuarioId,
            String acao,
            String detalhes,
            String resultado
    ) {
        registrar(new LogAuditoria(
                null,
                usuarioId,
                acao,
                ENTIDADE_BACKUP,
                null,
                resultado,
                machineName(),
                detalhes,
                Instant.now()
        ));
    }

    public void registrarBackupFalha(Optional<Long> usuarioId, String detalhes) {
        registrarBackup(usuarioId, ACAO_BACKUP_FALHA, detalhes, RESULTADO_FALHA);
    }

    public void registrarLoginFalha(String login, String motivo) {
        String detalhes = "login=" + login + "; motivo=" + motivo;
        registrar(new LogAuditoria(
                null,
                Optional.empty(),
                ACAO_LOGIN_FALHA,
                ENTIDADE_USUARIO,
                null,
                RESULTADO_FALHA,
                machineName(),
                detalhes,
                Instant.now()
        ));
    }

    private void registrar(LogAuditoria entrada) {
        auditoriaRepository.registrar(entrada);
    }

    private static String machineName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "local";
        }
    }
}
