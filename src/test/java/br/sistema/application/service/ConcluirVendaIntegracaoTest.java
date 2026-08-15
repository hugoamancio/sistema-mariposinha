package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.dto.PagamentoLinha;
import br.sistema.domain.model.auditoria.LogAuditoria;
import br.sistema.domain.model.usuario.PapelUsuario;
import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.domain.model.venda.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Teste de integração in-process (§22.2): conclusão de venda, port e auditoria.
 */
class ConcluirVendaIntegracaoTest {

    private final List<LogAuditoria> auditTrail = new ArrayList<>();
    private VendaServiceTest.FakeVendaRepository vendaRepository;
    private VendaServiceTest.FakeProdutoRepository produtoRepository;
    private VendaServiceTest.FakeConcluirVendaPort concluirVendaPort;
    private VendaService vendaService;

    @BeforeEach
    void setUp() {
        vendaRepository = new VendaServiceTest.FakeVendaRepository();
        produtoRepository = new VendaServiceTest.FakeProdutoRepository();
        concluirVendaPort = new VendaServiceTest.FakeConcluirVendaPort();
        SessionManager sessionManager = new SessionManager();
        AuthorizationService authorizationService = new AuthorizationService(sessionManager);
        AuditoriaService auditoriaService = new AuditoriaService(
                new br.sistema.application.support.InMemoryAuditoriaRepository(auditTrail::add));
        vendaService = new VendaService(
                vendaRepository,
                produtoRepository,
                new VendaServiceTest.FakeEtiquetaRepository(),
                concluirVendaPort,
                authorizationService,
                sessionManager,
                auditoriaService,
                new NotaFiscalService(
                        new VendaServiceTest.InMemoryNotaFiscalRepository(),
                        vendaRepository,
                        produtoRepository,
                        dados -> new br.sistema.application.port.fiscal.ResultadoEmissaoFiscal(
                                true,
                                java.util.Optional.of("1".repeat(44)),
                                java.util.Optional.of("/tmp/nf.xml"),
                                java.util.Optional.empty()),
                        (nota, xml) -> {},
                        authorizationService,
                        sessionManager,
                        auditoriaService));
        sessionManager.open(new SessionContext(2L, "vend", "Vend", PapelUsuario.VENDEDOR, Instant.now()));
        produtoRepository.save(VendaServiceTest.produtoAtivo("INT", "BC-INT", 10, new BigDecimal("40.00")));
    }

    @Test
    void concluirVenda_invocaPortERegistraAuditoria() {
        vendaService.adicionarPorCodigoBarras("BC-INT");
        Venda concluida = vendaService.concluirVenda(List.of(
                new PagamentoLinha(FormaPagamento.PIX, new BigDecimal("40.0000"), null, 1)));
        assertEquals(StatusVenda.CONCLUIDA, concluida.status());
        assertEquals(1, concluirVendaPort.invocations.get());
        assertTrue(auditTrail.stream()
                .anyMatch(a -> AuditoriaService.ACAO_VENDA_CONCLUIDA.equals(a.acao())));
    }
}
