package br.sistema.domain.model.fiscal;

/**
 * Código de Regime Tributário (CRT) do emitente.
 *
 * <p>Determina qual campo de tributação de ICMS vai no XML: empresas do Simples
 * Nacional informam <b>CSOSN</b>, empresas do regime normal informam <b>CST</b>.
 * Escolher errado aqui rejeita a nota na SEFAZ — por isso o regime é
 * configurado uma vez, no emitente, e não por produto.
 */
public enum RegimeTributario {

    SIMPLES_NACIONAL(1, "Simples Nacional"),
    SIMPLES_NACIONAL_EXCESSO(2, "Simples Nacional — excesso de sublimite de receita bruta"),
    REGIME_NORMAL(3, "Regime Normal");

    private final int crt;
    private final String rotulo;

    RegimeTributario(int crt, String rotulo) {
        this.crt = crt;
        this.rotulo = rotulo;
    }

    public int crt() {
        return crt;
    }

    public String rotulo() {
        return rotulo;
    }

    /** {@code true} quando a tributação de ICMS usa CSOSN em vez de CST. */
    public boolean usaCsosn() {
        return this != REGIME_NORMAL;
    }

    public static RegimeTributario porCrt(int crt) {
        for (RegimeTributario regime : values()) {
            if (regime.crt == crt) {
                return regime;
            }
        }
        throw new IllegalArgumentException("CRT desconhecido: " + crt);
    }
}
