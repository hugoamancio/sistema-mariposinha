package br.sistema.presentation.venda;

/**
 * Distingue um bip do leitor de código de barras da digitação de uma pessoa.
 *
 * <p>Para o computador, o leitor <em>é</em> um teclado: ele "digita" o código e,
 * dependendo da configuração, envia ENTER no fim. Quando não envia, alguém
 * precisa decidir que a leitura terminou. O que separa os dois é o ritmo — o
 * leitor emite caracteres em poucos milissegundos, enquanto ninguém digita três
 * caracteres seguidos com menos de {@value #INTERVALO_MAX_MS} ms entre eles.
 *
 * <p><b>Rajadas, não um placar global.</b> Uma pausa longa não invalida o que já
 * foi lido: ela apenas <em>começa uma rajada nova</em>. Isso importa porque um
 * leitor pode engasgar no meio do código (USB HID com troca de layout, hub
 * lento). Se uma pausa desqualificasse a sequência inteira, o código completo
 * ficaria parado no campo sem nunca ser enviado — exatamente a falha silenciosa
 * que se quer evitar. Com rajadas, o trecho final ainda é reconhecido como
 * leitura e o campo inteiro (que já contém o código completo) é enviado.
 *
 * <p><b>A espera é derivada, não fixa.</b> {@link #esperaSugeridaMs()} devolve um
 * múltiplo do intervalo médio realmente observado, limitado a
 * [{@value #ESPERA_MIN_MS}, {@value #ESPERA_MAX_MS}] ms. Um leitor rápido fecha
 * rápido; um lento ganha folga. Como cada caractere reinicia a espera, ela só
 * termina depois que o leitor efetivamente parou — não no meio do código.
 *
 * <p>Classe pura, sem JavaFX, justamente para essa decisão poder ser testada sem
 * subir interface gráfica.
 */
final class ScannerRitmo {

    /** Intervalo máximo entre teclas para elas ainda pertencerem à mesma rajada. */
    static final long INTERVALO_MAX_MS = 50;

    /**
     * Caracteres em ritmo de máquina necessários para acreditar que é um leitor.
     * Três caracteres significam dois intervalos medidos — um só poderia ser
     * coincidência de duas teclas rápidas.
     */
    static final int MIN_CARACTERES_RAJADA = 3;

    /** Códigos menores que isso não são enviados sozinhos; exigem ENTER. */
    static final int MIN_CARACTERES_CODIGO = 4;

    static final long ESPERA_MIN_MS = 70;
    static final long ESPERA_MAX_MS = 250;

    /** Folga sobre o intervalo médio antes de considerar a leitura encerrada. */
    private static final long FATOR_ESPERA = 8;

    private long ultimoMs;
    private int caracteresRajada;
    private long somaIntervalos;

    /** Registra a chegada de um caractere no campo. */
    void registrar(long agoraMs) {
        if (caracteresRajada == 0) {
            iniciarRajada(agoraMs);
            return;
        }
        long intervalo = agoraMs - ultimoMs;
        if (intervalo > INTERVALO_MAX_MS) {
            iniciarRajada(agoraMs);
            return;
        }
        ultimoMs = agoraMs;
        caracteresRajada++;
        somaIntervalos += intervalo;
    }

    /** Recomeça a observação (campo limpo ou código já enviado). */
    void limpar() {
        ultimoMs = 0;
        caracteresRajada = 0;
        somaIntervalos = 0;
    }

    /**
     * {@code true} quando a rajada atual só pode ter vindo de um leitor e o campo
     * já tem um código de tamanho plausível.
     *
     * @param tamanhoCampo tamanho do texto acumulado no campo — e não da rajada,
     *                     para que um código interrompido no meio ainda seja
     *                     enviado por inteiro.
     */
    boolean pareceLeitura(int tamanhoCampo) {
        return caracteresRajada >= MIN_CARACTERES_RAJADA
                && tamanhoCampo >= MIN_CARACTERES_CODIGO;
    }

    /** Quanto esperar sem novos caracteres antes de dar a leitura por encerrada. */
    long esperaSugeridaMs() {
        if (caracteresRajada < 2) {
            return ESPERA_MAX_MS;
        }
        long intervaloMedio = somaIntervalos / (caracteresRajada - 1);
        return Math.clamp(intervaloMedio * FATOR_ESPERA, ESPERA_MIN_MS, ESPERA_MAX_MS);
    }

    private void iniciarRajada(long agoraMs) {
        ultimoMs = agoraMs;
        caracteresRajada = 1;
        somaIntervalos = 0;
    }
}
