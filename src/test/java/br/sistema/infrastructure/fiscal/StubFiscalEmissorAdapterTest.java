package br.sistema.infrastructure.fiscal;

import br.sistema.application.port.fiscal.DadosEmissaoFiscal;
import br.sistema.application.port.fiscal.ResultadoEmissaoFiscal;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StubFiscalEmissorAdapterTest {

    @Test
    void emit_sucessoComChaveEArquivo() {
        StubFiscalEmissorAdapter adapter = new StubFiscalEmissorAdapter();
        DadosEmissaoFiscal dados = sampleDados("000000001");
        ResultadoEmissaoFiscal resultado = adapter.emit(dados);

        assertTrue(resultado.sucesso());
        assertTrue(resultado.chaveAcesso().isPresent());
        assertEquals(44, resultado.chaveAcesso().get().length());
        assertTrue(resultado.xmlPath().isPresent());
        assertTrue(Files.exists(Path.of(resultado.xmlPath().get())));
    }

    @Test
    void emit_forcingFailure() {
        ResultadoEmissaoFiscal resultado = StubFiscalEmissorAdapter.forcingFailure().emit(sampleDados("000000002"));
        assertTrue(!resultado.sucesso());
        assertTrue(resultado.mensagemErro().isPresent());
    }

    @Test
    void status_reportaQueNaoHaIntegracaoReal() {
        // A tela de Notas fiscais usa isso para avisar o operador em vez de
        // exibir uma lista vazia sem explicação.
        var status = new StubFiscalEmissorAdapter().status();
        assertTrue(!status.integracaoReal());
        assertTrue(!status.descricao().isBlank());
    }

    private static DadosEmissaoFiscal sampleDados(String numeroNota) {
        return new DadosEmissaoFiscal(
                1L,
                100L,
                numeroNota,
                Optional.of("1"),
                new BigDecimal("50.00"),
                Instant.now(),
                List.of(new DadosEmissaoFiscal.LinhaEmissaoFiscal("P1", "Produto teste", 1, new BigDecimal("50.00")))
        );
    }
}
