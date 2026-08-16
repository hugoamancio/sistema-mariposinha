package br.sistema.application.port.fiscal;

/**
 * Porta de saída para a emissão fiscal.
 *
 * <p>Deliberadamente agnóstica quanto ao caminho escolhido: um adaptador pode
 * falar direto com os webservices da SEFAZ, passar por um gateway REST de
 * terceiro ou simular tudo localmente. Trocar de provedor deve custar uma
 * implementação nova e uma linha no {@code ServiceRegistry} — nada além disso.
 *
 * <p>Os métodos com corpo padrão declaram-se indisponíveis em vez de lançarem
 * erro genérico: um emissor simulado não cancela nada, e a interface precisa
 * poder perguntar isso antes de oferecer o botão ao operador.
 */
public interface FiscalEmissorPort {

    /**
     * Emite o documento fiscal. Falhas de negócio ou da SEFAZ voltam como
     * resultado ({@code sucesso=false} com {@code statusSugerido}); exceções não
     * verificadas indicam apenas erro de programação.
     */
    ResultadoEmissaoFiscal emit(DadosEmissaoFiscal dados);

    /**
     * Descreve o estado da integração fiscal para a interface. Um adaptador que
     * não fala com a SEFAZ (stub/homologação) deve reportar
     * {@code integracaoReal=false} para que a tela de Notas fiscais explique isso
     * ao operador em vez de dar a impressão de que a nota tem valor fiscal.
     */
    default StatusIntegracaoFiscal status() {
        return StatusIntegracaoFiscal.REAL;
    }

    /**
     * Reconsulta o desfecho de uma nota deixada em processamento.
     *
     * <p>Necessária porque a autorização pode ser assíncrona: o sistema recebe um
     * recibo na hora e o resultado só depois. Sem reconsulta, uma nota
     * legitimamente autorizada ficaria eternamente "aguardando" na tela.
     */
    default ResultadoEmissaoFiscal consultar(String chaveOuRecibo) {
        return ResultadoEmissaoFiscal.falhaTecnica(
                "Consulta à SEFAZ não disponível no emissor configurado");
    }

    /**
     * Cancela uma nota autorizada, dentro do prazo legal.
     *
     * @param justificativa texto enviado à SEFAZ (mínimo de 15 caracteres)
     */
    default ResultadoEmissaoFiscal cancelar(String chaveAcesso, String justificativa) {
        return ResultadoEmissaoFiscal.falhaTecnica(
                "Cancelamento não disponível no emissor configurado");
    }

    /**
     * Inutiliza uma faixa de numeração.
     *
     * <p>É o desfecho formal de um número consumido que nunca virou nota
     * autorizada. Sem isso a sequência fica com buracos inexplicados perante o
     * fisco.
     */
    default ResultadoEmissaoFiscal inutilizar(
            String serie, long numeroInicial, long numeroFinal, String justificativa) {
        return ResultadoEmissaoFiscal.falhaTecnica(
                "Inutilização de numeração não disponível no emissor configurado");
    }

    /** {@code true} se este emissor implementa cancelamento junto à SEFAZ. */
    default boolean suportaCancelamento() {
        return false;
    }

    /** Estado da configuração fiscal exposto à camada de apresentação. */
    record StatusIntegracaoFiscal(boolean integracaoReal, String descricao) {

        public static final StatusIntegracaoFiscal REAL =
                new StatusIntegracaoFiscal(true, "Emissão fiscal configurada.");
    }
}
