package br.sistema.presentation.venda;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * O envio automático (leitor sem sufixo ENTER) só pode disparar para o que
 * realmente veio de um leitor. Um falso positivo aqui significa o PDV adicionar
 * um produto enquanto o operador ainda está digitando; um falso negativo
 * significa o código completo parado no campo, sem nunca ser adicionado.
 */
class ScannerRitmoTest {

    private static final int EAN13 = 13;

    // ------------------------------------------------------------------
    // Reconhecimento do leitor
    // ------------------------------------------------------------------

    @Test
    void bipDoLeitorEhReconhecido() {
        ScannerRitmo ritmo = new ScannerRitmo();
        digitar(ritmo, 1000, 8, EAN13); // leitor típico: ~8 ms por caractere

        assertTrue(ritmo.pareceLeitura(EAN13));
    }

    @Test
    void bipsConsecutivosSaoTodosReconhecidos() {
        // BIP → BIP → BIP → BIP → BIP: o caixa passa cinco produtos seguidos e
        // nenhuma leitura pode deixar de ser reconhecida.
        ScannerRitmo ritmo = new ScannerRitmo();
        long relogio = 1000;
        for (int bip = 0; bip < 5; bip++) {
            digitar(ritmo, relogio, 8, EAN13);
            assertTrue(ritmo.pareceLeitura(EAN13), "bip " + (bip + 1) + " deveria ser reconhecido");
            ritmo.limpar(); // o PDV limpa campo e ritmo após adicionar
            relogio += 400; // operador leva ~400 ms até o próximo produto
        }
    }

    @Test
    void noLimiteDeCaracteresJaConta() {
        ScannerRitmo ritmo = new ScannerRitmo();
        digitar(ritmo, 1000, 8, ScannerRitmo.MIN_CARACTERES_CODIGO);

        assertTrue(ritmo.pareceLeitura(ScannerRitmo.MIN_CARACTERES_CODIGO));
    }

    // ------------------------------------------------------------------
    // Digitação manual não pode ser confundida
    // ------------------------------------------------------------------

    @Test
    void digitacaoHumanaNaoEhConfundidaComBip() {
        ScannerRitmo ritmo = new ScannerRitmo();
        digitar(ritmo, 1000, 120, 10); // datilografia rápida: ~120 ms por tecla

        assertFalse(ritmo.pareceLeitura(10));
    }

    @Test
    void digitacaoRapidaLogoAcimaDoLimiteAindaNaoDispara() {
        ScannerRitmo ritmo = new ScannerRitmo();
        digitar(ritmo, 1000, ScannerRitmo.INTERVALO_MAX_MS + 1, 12);

        assertFalse(ritmo.pareceLeitura(12));
    }

    @Test
    void duasTeclasRapidasNaoBastamParaParecerLeitura() {
        // Um par rápido acontece ao digitar; duas teclas dão só um intervalo
        // medido, evidência fraca demais para adicionar um produto sozinho.
        ScannerRitmo ritmo = new ScannerRitmo();
        digitar(ritmo, 1000, 200, 6);
        ritmo.registrar(3000);
        ritmo.registrar(3005);

        assertFalse(ritmo.pareceLeitura(8));
    }

    @Test
    void codigoCurtoDemaisExigeEnterMesmoVindoRapido() {
        ScannerRitmo ritmo = new ScannerRitmo();
        digitar(ritmo, 1000, 8, ScannerRitmo.MIN_CARACTERES_CODIGO - 1);

        assertFalse(ritmo.pareceLeitura(ScannerRitmo.MIN_CARACTERES_CODIGO - 1));
    }

    @Test
    void campoVazioNuncaEhLeitura() {
        assertFalse(new ScannerRitmo().pareceLeitura(0));
    }

    // ------------------------------------------------------------------
    // Robustez: engasgo do leitor no meio do código
    // ------------------------------------------------------------------

    @Test
    void engasgoNoMeioNaoImpedeOEnvioDoCodigoCompleto() {
        // Regressão: com um placar global, uma pausa no meio desqualificava a
        // sequência inteira e o código completo ficava parado no campo para
        // sempre. Com rajadas, o trecho final ainda é reconhecido.
        ScannerRitmo ritmo = new ScannerRitmo();
        digitar(ritmo, 1000, 8, 8);
        long apos = 1000 + 8 * 8 + 300; // engasgo de 300 ms
        digitar(ritmo, apos, 8, 5);

        assertTrue(ritmo.pareceLeitura(EAN13),
                "o campo já contém o código inteiro; a rajada final confirma que é leitura");
    }

    @Test
    void fragmentoCurtoAposEngasgoNaoDisparaSozinho() {
        // Só dois caracteres depois da pausa: evidência insuficiente.
        ScannerRitmo ritmo = new ScannerRitmo();
        digitar(ritmo, 1000, 8, 8);
        digitar(ritmo, 2000, 8, 2);

        assertFalse(ritmo.pareceLeitura(10));
    }

    @Test
    void limparRecomecaAObservacao() {
        ScannerRitmo ritmo = new ScannerRitmo();
        digitar(ritmo, 1000, 300, 5);
        assertFalse(ritmo.pareceLeitura(5));

        ritmo.limpar();
        digitar(ritmo, 5000, 8, EAN13);

        assertTrue(ritmo.pareceLeitura(EAN13), "após limpar, um bip novo deve ser reconhecido");
    }

    // ------------------------------------------------------------------
    // Espera adaptativa (não é um timeout fixo)
    // ------------------------------------------------------------------

    @Test
    void esperaAcompanhaORitmoMedido() {
        ScannerRitmo rapido = new ScannerRitmo();
        digitar(rapido, 1000, 5, EAN13);

        ScannerRitmo lento = new ScannerRitmo();
        digitar(lento, 1000, 40, EAN13);

        assertTrue(rapido.esperaSugeridaMs() < lento.esperaSugeridaMs(),
                "leitor lento precisa de mais folga que leitor rápido");
    }

    @Test
    void esperaFicaDentroDosLimites() {
        ScannerRitmo instantaneo = new ScannerRitmo();
        digitar(instantaneo, 1000, 0, EAN13);
        assertEquals(ScannerRitmo.ESPERA_MIN_MS, instantaneo.esperaSugeridaMs());

        ScannerRitmo arrastado = new ScannerRitmo();
        digitar(arrastado, 1000, ScannerRitmo.INTERVALO_MAX_MS, EAN13);
        assertEquals(ScannerRitmo.ESPERA_MAX_MS, arrastado.esperaSugeridaMs());
    }

    @Test
    void esperaNuncaEncurtaAntesDeMedirIntervalo() {
        ScannerRitmo ritmo = new ScannerRitmo();
        ritmo.registrar(1000);

        assertEquals(ScannerRitmo.ESPERA_MAX_MS, ritmo.esperaSugeridaMs(),
                "com um caractere só não há intervalo medido: usa a folga máxima");
    }

    /**
     * A espera precisa ser maior que o intervalo entre caracteres, senão ela
     * venceria no meio do código e enviaria um pedaço.
     */
    @Test
    void esperaSempreMaiorQueOIntervaloEntreCaracteres() {
        for (long intervalo = 0; intervalo <= ScannerRitmo.INTERVALO_MAX_MS; intervalo++) {
            ScannerRitmo ritmo = new ScannerRitmo();
            digitar(ritmo, 1000, intervalo, EAN13);
            assertTrue(ritmo.esperaSugeridaMs() > intervalo,
                    "intervalo " + intervalo + " ms geraria envio de código parcial");
        }
    }

    private static void digitar(ScannerRitmo ritmo, long inicioMs, long intervaloMs, int quantidade) {
        for (int i = 0; i < quantidade; i++) {
            ritmo.registrar(inicioMs + i * intervaloMs);
        }
    }
}
