package br.sistema.domain.model.fiscal;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmitenteTest {

    @Test
    void emitenteNaoConfiguradoListaTudoQueFalta() {
        Emitente emitente = Emitente.naoConfigurado();

        assertFalse(emitente.configurado());
        List<String> pendencias = emitente.pendencias();
        assertTrue(pendencias.contains("CNPJ"));
        assertTrue(pendencias.contains("Razão social"));
        assertTrue(pendencias.stream().anyMatch(p -> p.startsWith("Inscrição Estadual")));
        assertTrue(pendencias.stream().anyMatch(p -> p.startsWith("Código IBGE")));
    }

    /**
     * O ponto da lista de pendências é dizer o que fazer. "CNPJ inválido" e
     * "CNPJ ausente" pedem ações diferentes e por isso são mensagens diferentes.
     */
    @Test
    void distingueCnpjAusenteDeCnpjInvalido() {
        assertTrue(Emitente.naoConfigurado().pendencias().contains("CNPJ"));

        Emitente comCnpjErrado = comCnpj("11222333000182");
        assertTrue(comCnpjErrado.pendencias().stream()
                .anyMatch(p -> p.contains("inválido")));
    }

    @Test
    void emitenteCompletoNaoTemPendencias() {
        assertTrue(completo().configurado());
        assertEquals(List.of(), completo().pendencias());
    }

    @Test
    void normalizaCnpjUfEInscricaoEstadual() {
        Emitente emitente = new Emitente(
                "11.222.333/0001-81",
                "  Loja Teste LTDA  ",
                Optional.of("Mariposinha"),
                "isento",
                RegimeTributario.SIMPLES_NACIONAL,
                AmbienteFiscal.HOMOLOGACAO,
                "1",
                new Emitente.Endereco("Rua A", "10", Optional.empty(), "Centro",
                        "Uberlândia", "3170206", "mg", "38400-000"));

        assertEquals("11222333000181", emitente.cnpj());
        assertEquals("Loja Teste LTDA", emitente.razaoSocial());
        assertEquals("ISENTO", emitente.inscricaoEstadual());
        assertEquals("MG", emitente.endereco().uf());
        assertEquals("38400000", emitente.endereco().cep());
    }

    /** Série em branco não pode virar nota sem série; cai no padrão "1". */
    @Test
    void serieVaziaCaiNoPadrao() {
        assertEquals("1", comSerie("").serieNfce());
        assertEquals("2", comSerie("2").serieNfce());
    }

    /**
     * O padrão seguro é homologação: um emitente mal carregado nunca deve
     * acabar emitindo documento com efeito fiscal por omissão.
     */
    @Test
    void ambienteNuloCaiEmHomologacao() {
        Emitente emitente = new Emitente(
                "", "", Optional.empty(), "",
                null, null, "1", null);

        assertEquals(AmbienteFiscal.HOMOLOGACAO, emitente.ambiente());
        assertEquals(RegimeTributario.SIMPLES_NACIONAL, emitente.regime());
    }

    @Test
    void nomeExibicaoPreferereNomeFantasia() {
        assertEquals("Mariposinha", completo().nomeExibicao());
        assertEquals("Loja Teste LTDA", comCnpj("11222333000181").nomeExibicao());
    }

    // ------------------------------------------------------------------ apoio

    private static Emitente completo() {
        return new Emitente(
                "11222333000181",
                "Loja Teste LTDA",
                Optional.of("Mariposinha"),
                "ISENTO",
                RegimeTributario.SIMPLES_NACIONAL,
                AmbienteFiscal.HOMOLOGACAO,
                "1",
                new Emitente.Endereco("Rua A", "10", Optional.empty(), "Centro",
                        "Uberlândia", "3170206", "MG", "38400000"));
    }

    private static Emitente comCnpj(String cnpj) {
        return new Emitente(
                cnpj, "Loja Teste LTDA", Optional.empty(), "ISENTO",
                RegimeTributario.SIMPLES_NACIONAL, AmbienteFiscal.HOMOLOGACAO, "1",
                Emitente.Endereco.vazio());
    }

    private static Emitente comSerie(String serie) {
        return new Emitente(
                "11222333000181", "Loja", Optional.empty(), "ISENTO",
                RegimeTributario.SIMPLES_NACIONAL, AmbienteFiscal.HOMOLOGACAO, serie,
                Emitente.Endereco.vazio());
    }
}
