package br.sistema.domain.model.dashboard;

/**
 * Passo do eixo do tempo no gráfico do painel.
 *
 * <p>Existe para o gráfico não virar uma parede de rótulos ilegíveis: um dia
 * inteiro se lê por hora, algumas semanas se leem por dia e um ano se lê por
 * mês. A escolha é derivada do período em
 * {@link DashboardRegras#granularidadePara}.
 */
public enum Granularidade {
    HORA,
    DIA,
    MES
}
