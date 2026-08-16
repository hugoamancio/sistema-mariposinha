package br.sistema.domain.model.fiscal;

/**
 * Origem da mercadoria (tabela A do CST de ICMS), obrigatória em cada item da nota.
 *
 * <p>Para uma loja de varejo que compra de fornecedor nacional, o valor é quase
 * sempre {@link #NACIONAL}; os demais existem porque produto importado tem
 * tratamento tributário distinto.
 */
public enum OrigemMercadoria {

    NACIONAL(0, "0 — Nacional"),
    ESTRANGEIRA_IMPORTACAO_DIRETA(1, "1 — Estrangeira, importação direta"),
    ESTRANGEIRA_MERCADO_INTERNO(2, "2 — Estrangeira, adquirida no mercado interno"),
    NACIONAL_IMPORTACAO_SUPERIOR_40(3, "3 — Nacional, conteúdo de importação acima de 40%"),
    NACIONAL_PROCESSOS_BASICOS(4, "4 — Nacional, produção conforme processos produtivos básicos"),
    NACIONAL_IMPORTACAO_INFERIOR_40(5, "5 — Nacional, conteúdo de importação até 40%"),
    ESTRANGEIRA_IMPORTACAO_DIRETA_SEM_SIMILAR(6, "6 — Estrangeira, importação direta, sem similar nacional"),
    ESTRANGEIRA_MERCADO_INTERNO_SEM_SIMILAR(7, "7 — Estrangeira, mercado interno, sem similar nacional"),
    NACIONAL_IMPORTACAO_SUPERIOR_70(8, "8 — Nacional, conteúdo de importação acima de 70%");

    private final int codigo;
    private final String rotulo;

    OrigemMercadoria(int codigo, String rotulo) {
        this.codigo = codigo;
        this.rotulo = rotulo;
    }

    public int codigo() {
        return codigo;
    }

    public String rotulo() {
        return rotulo;
    }

    @Override
    public String toString() {
        return rotulo;
    }

    public static OrigemMercadoria porCodigo(int codigo) {
        for (OrigemMercadoria origem : values()) {
            if (origem.codigo == codigo) {
                return origem;
            }
        }
        throw new IllegalArgumentException("Origem de mercadoria desconhecida: " + codigo);
    }
}
