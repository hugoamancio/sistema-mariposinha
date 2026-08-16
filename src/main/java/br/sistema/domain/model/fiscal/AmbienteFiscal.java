package br.sistema.domain.model.fiscal;

/**
 * Ambiente de emissão perante a SEFAZ.
 *
 * <p>O código numérico é o {@code tpAmb} do layout da NF-e/NFC-e. A distinção
 * não é cosmética: nota emitida em {@link #PRODUCAO} é documento fiscal com
 * efeito jurídico, enquanto {@link #HOMOLOGACAO} serve para testes e exige, por
 * exigência do próprio fisco, a razão social do destinatário substituída por
 * um texto padrão de aviso.
 */
public enum AmbienteFiscal {

    PRODUCAO(1, "Produção"),
    HOMOLOGACAO(2, "Homologação");

    /** Razão social obrigatória no destinatário quando se emite em homologação. */
    public static final String RAZAO_SOCIAL_HOMOLOGACAO =
            "NF-E EMITIDA EM AMBIENTE DE HOMOLOGACAO - SEM VALOR FISCAL";

    private final int codigo;
    private final String rotulo;

    AmbienteFiscal(int codigo, String rotulo) {
        this.codigo = codigo;
        this.rotulo = rotulo;
    }

    public int codigo() {
        return codigo;
    }

    public String rotulo() {
        return rotulo;
    }

    public boolean ehProducao() {
        return this == PRODUCAO;
    }

    public static AmbienteFiscal porCodigo(int codigo) {
        for (AmbienteFiscal ambiente : values()) {
            if (ambiente.codigo == codigo) {
                return ambiente;
            }
        }
        throw new IllegalArgumentException("Ambiente fiscal desconhecido: " + codigo);
    }
}
