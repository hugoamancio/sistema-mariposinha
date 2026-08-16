package br.sistema.presentation.component;

import javafx.scene.control.TextFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Máscara de moeda para campos de preço, no comportamento de teclado de PDV: os
 * dígitos entram pela direita e a vírgula já está posta.
 *
 * <p>Digitar {@code 4}, {@code 9}, {@code 9}, {@code 0} produz
 * {@code 49,90} — o operador nunca digita a vírgula, e o campo nunca fica sem
 * centavos. Isso elimina a ambiguidade que um campo de texto livre cria: "50"
 * quer dizer cinquenta reais ou cinquenta centavos? Aqui não há como errar,
 * porque as duas últimas casas são sempre centavos.
 *
 * <p>Vale para quem apaga também: apagar de {@code 49,90} devolve {@code 4,99},
 * e não um campo em estado inválido.
 */
public final class MoedaTextFormatter {

    /** Teto de dígitos aceitos — R$ 999.999.999,99. */
    private static final int MAX_DIGITOS = 11;

    private static final DecimalFormat FORMATO;

    static {
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(Locale.forLanguageTag("pt-BR"));
        simbolos.setDecimalSeparator(',');
        simbolos.setGroupingSeparator('.');
        FORMATO = new DecimalFormat("#,##0.00", simbolos);
    }

    private MoedaTextFormatter() {
    }

    /**
     * Formatter a ser instalado em um {@code TextField}. Reescreve o campo
     * inteiro a cada tecla, o que mantém a máscara consistente independentemente
     * de onde estava o cursor — colar texto, apagar no meio, tudo converge para
     * o mesmo formato.
     */
    public static TextFormatter<String> criar() {
        return new TextFormatter<>(mudanca -> {
            if (!mudanca.isContentChange()) {
                return mudanca; // só moveu cursor ou seleção
            }
            String digitos = somenteDigitos(mudanca.getControlNewText());
            if (digitos.length() > MAX_DIGITOS) {
                return null; // recusa a tecla em vez de truncar em silêncio
            }
            String formatado = formatarDigitos(digitos);
            mudanca.setRange(0, mudanca.getControlText().length());
            mudanca.setText(formatado);
            // Cursor sempre ao fim: os dígitos entram pela direita, então é o
            // único lugar onde ele faz sentido.
            mudanca.setCaretPosition(formatado.length());
            mudanca.setAnchor(formatado.length());
            return mudanca;
        });
    }

    /** Texto inicial do campo, já com centavos. */
    public static String zero() {
        return "0,00";
    }

    /** Formata um valor do domínio para exibição no campo. */
    public static String formatar(BigDecimal valor) {
        if (valor == null) {
            return zero();
        }
        return FORMATO.format(valor.setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * Lê o valor digitado. Interpreta sempre as duas últimas casas como
     * centavos, coerente com o que a máscara mostra.
     *
     * @return o valor, ou {@link BigDecimal#ZERO} se o campo estiver vazio
     */
    public static BigDecimal valorDe(String texto) {
        String digitos = somenteDigitos(texto);
        if (digitos.isEmpty()) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(digitos).movePointLeft(2);
    }

    private static String formatarDigitos(String digitos) {
        if (digitos.isEmpty()) {
            return zero();
        }
        return FORMATO.format(new BigDecimal(digitos).movePointLeft(2));
    }

    private static String somenteDigitos(String texto) {
        if (texto == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(texto.length());
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c >= '0' && c <= '9') {
                sb.append(c);
            }
        }
        // Zeros à esquerda não significam nada e fariam o campo estourar o
        // limite de dígitos sem que o valor tivesse crescido.
        int inicio = 0;
        while (inicio < sb.length() - 1 && sb.charAt(inicio) == '0') {
            inicio++;
        }
        return sb.substring(inicio);
    }
}
