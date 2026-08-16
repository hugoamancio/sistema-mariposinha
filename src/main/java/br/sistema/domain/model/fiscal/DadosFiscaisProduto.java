package br.sistema.domain.model.fiscal;

import java.util.Optional;

/**
 * Classificação fiscal de um produto — o que a SEFAZ exige por item da nota e
 * que o cadastro comercial (nome, cor, tamanho, preço) não cobre.
 *
 * <p>Fica agrupado em um record próprio, e não solto em {@code Produto}, por
 * dois motivos: mantém o cadastro comercial legível, e deixa explícito que esse
 * bloco pode estar <b>inteiramente vazio</b> — é o estado de todo produto já
 * cadastrado antes da integração fiscal existir. Produto sem estes dados
 * simplesmente não pode compor uma nota; ver {@link #completoParaEmissao()}.
 *
 * <p>Os valores corretos de NCM, CFOP e CST/CSOSN vêm do contador da loja.
 * Aqui só se guarda e se confere formato.
 */
public record DadosFiscaisProduto(
        Optional<String> ncm,
        Optional<String> cest,
        Optional<String> cfop,
        Optional<String> unidadeComercial,
        OrigemMercadoria origem,
        Optional<String> cstIcms,
        Optional<String> cstPis,
        Optional<String> cstCofins,
        Optional<String> gtin
) {

    /** Unidade adotada quando o cadastro não informa outra. */
    public static final String UNIDADE_PADRAO = "UN";

    public DadosFiscaisProduto {
        ncm = normalizar(ncm);
        cest = normalizar(cest);
        cfop = normalizar(cfop);
        unidadeComercial = normalizar(unidadeComercial);
        cstIcms = normalizar(cstIcms);
        cstPis = normalizar(cstPis);
        cstCofins = normalizar(cstCofins);
        gtin = normalizar(gtin);
        origem = origem == null ? OrigemMercadoria.NACIONAL : origem;
    }

    /** Bloco fiscal não preenchido — o estado de todo produto legado. */
    public static DadosFiscaisProduto vazio() {
        return new DadosFiscaisProduto(
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                OrigemMercadoria.NACIONAL,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    /**
     * {@code true} quando há o mínimo para montar o item da nota: NCM, CFOP e
     * situação tributária do ICMS. Sem os três a SEFAZ rejeita.
     */
    public boolean completoParaEmissao() {
        return ncm.isPresent() && cfop.isPresent() && cstIcms.isPresent();
    }

    /** Unidade a usar na nota, caindo em {@link #UNIDADE_PADRAO} se não informada. */
    public String unidadeOuPadrao() {
        return unidadeComercial.orElse(UNIDADE_PADRAO);
    }

    /**
     * GTIN a enviar na nota. Quando o produto não tem código de barras válido de
     * fabricante, o layout exige o literal {@code SEM GTIN} — mandar o código
     * interno da loja nesse campo é rejeição certa.
     */
    public String gtinOuSemGtin() {
        return gtin.filter(FiscalRegras::gtinValido).orElse("SEM GTIN");
    }

    /** Lista legível do que falta, para a interface explicar em vez de só recusar. */
    public String descreverPendencias() {
        StringBuilder faltando = new StringBuilder();
        if (ncm.isEmpty()) {
            faltando.append("NCM");
        }
        if (cfop.isEmpty()) {
            faltando.append(faltando.isEmpty() ? "" : ", ").append("CFOP");
        }
        if (cstIcms.isEmpty()) {
            faltando.append(faltando.isEmpty() ? "" : ", ").append("CST/CSOSN de ICMS");
        }
        return faltando.toString();
    }

    private static Optional<String> normalizar(Optional<String> valor) {
        if (valor == null || valor.isEmpty()) {
            return Optional.empty();
        }
        String limpo = valor.get().trim();
        return limpo.isEmpty() ? Optional.empty() : Optional.of(limpo);
    }
}
