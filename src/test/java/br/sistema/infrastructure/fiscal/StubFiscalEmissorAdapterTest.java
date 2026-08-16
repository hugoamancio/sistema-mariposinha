package br.sistema.infrastructure.fiscal;

import br.sistema.application.port.fiscal.DadosEmissaoFiscal;
import br.sistema.application.port.fiscal.ResultadoEmissaoFiscal;
import br.sistema.domain.model.fiscal.AmbienteFiscal;
import br.sistema.domain.model.fiscal.DestinatarioNota;
import br.sistema.domain.model.fiscal.Emitente;
import br.sistema.domain.model.fiscal.FiscalRegras;
import br.sistema.domain.model.fiscal.RegimeTributario;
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

    /**
     * A chave simulada tem que ser estruturalmente válida, com dígito
     * verificador que fecha.
     *
     * <p>Antes ela era "3526" seguido de dígitos aleatórios: um valor que passa
     * numa conferência visual e é recusado no primeiro contato com a SEFAZ. Um
     * simulador que produz lixo com aparência de chave valida um caminho que não
     * existe — é pior que não ter simulador.
     */
    @Test
    void chaveSimuladaTemEstruturaEDigitoVerificadorValidos() {
        ResultadoEmissaoFiscal resultado =
                new StubFiscalEmissorAdapter().emit(sampleDadosComEmitente("000000007"));

        String chave = resultado.chaveAcesso().orElseThrow();
        assertEquals(44, chave.length());
        assertTrue(FiscalRegras.chaveAcessoValida(chave),
                "dígito verificador da chave não confere: " + chave);

        // Campos posicionais do layout, conferidos onde devem estar.
        assertEquals("35", chave.substring(0, 2), "cUF de São Paulo");
        assertEquals("11222333000181", chave.substring(6, 20), "CNPJ do emitente");
        assertEquals("65", chave.substring(20, 22), "modelo NFC-e");
        assertEquals("000000007", chave.substring(25, 34), "número da nota");
    }

    /** Emitente ausente não pode derrubar a simulação — usa CNPJ zerado. */
    @Test
    void emiteMesmoSemEmitenteConfigurado() {
        ResultadoEmissaoFiscal resultado =
                new StubFiscalEmissorAdapter().emit(sampleDados("000000008"));

        String chave = resultado.chaveAcesso().orElseThrow();
        assertTrue(resultado.sucesso());
        assertTrue(FiscalRegras.chaveAcessoValida(chave));
        assertEquals("00000000000000", chave.substring(6, 20));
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

    private static DadosEmissaoFiscal sampleDadosComEmitente(String numeroNota) {
        Emitente emitente = new Emitente(
                "11222333000181",
                "Loja Teste LTDA",
                Optional.of("Mariposinha"),
                "ISENTO",
                RegimeTributario.SIMPLES_NACIONAL,
                AmbienteFiscal.HOMOLOGACAO,
                "1",
                new Emitente.Endereco("Rua A", "10", Optional.empty(), "Centro",
                        "São Paulo", "3550308", "SP", "01001000"));

        return new DadosEmissaoFiscal(
                1L,
                100L,
                numeroNota,
                Optional.of("1"),
                new BigDecimal("50.00"),
                Instant.now(),
                List.of(new DadosEmissaoFiscal.LinhaEmissaoFiscal("P1", "Produto teste", 1, new BigDecimal("50.00"))),
                emitente,
                DestinatarioNota.naoIdentificado(),
                List.of()
        );
    }
}
