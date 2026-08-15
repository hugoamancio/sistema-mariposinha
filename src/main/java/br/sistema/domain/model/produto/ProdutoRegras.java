package br.sistema.domain.model.produto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public final class ProdutoRegras {

    private static final Pattern CODIGO_PATTERN = Pattern.compile("^[A-Z0-9][A-Z0-9_-]{0,49}$");
    private static final int CODIGO_BARRAS_MAX_LENGTH = 50;

    private ProdutoRegras() {
    }

    public static String normalizeCodigo(String codigo) {
        return codigo.trim().toUpperCase(Locale.ROOT);
    }

    public static void validarFormatoCodigo(String codigo) {
        String normalized = normalizeCodigo(codigo);
        if (!CODIGO_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Código inválido: use letras, números, hífen ou sublinhado (máx. 50 caracteres)"
            );
        }
    }

    public static void validarCodigoBarras(Optional<String> codigoBarras) {
        if (codigoBarras == null || codigoBarras.isEmpty()) {
            return;
        }
        String value = codigoBarras.get();
        if (value.isBlank()) {
            throw new IllegalArgumentException("Código de barras não pode ser vazio");
        }
        if (value.length() > CODIGO_BARRAS_MAX_LENGTH) {
            throw new IllegalArgumentException("Código de barras deve ter no máximo 50 caracteres");
        }
    }

    public static BigDecimal calcularMargemLucro(BigDecimal custo, BigDecimal venda) {
        if (venda == null || venda.signum() <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        BigDecimal custoSeguro = custo != null ? custo : BigDecimal.ZERO;
        return venda.subtract(custoSeguro)
                .divide(venda, 4, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
    }

    public static boolean ehVendavel(Produto produto) {
        return produto.status() == StatusProduto.ATIVO && produto.quantidade() > 0;
    }

    public static void validarPrecoCusto(BigDecimal precoCusto) {
        if (precoCusto == null || precoCusto.signum() < 0) {
            throw new IllegalArgumentException("Preço de custo deve ser maior ou igual a zero");
        }
    }
}
