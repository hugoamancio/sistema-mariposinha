package br.sistema.presentation.component;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Testa a leitura e a formatação da máscara de moeda.
 *
 * <p>O filtro de digitação em si depende do toolkit JavaFX e não é exercitado
 * aqui; o que importa e é testável sem interface é a regra que sustenta a
 * máscara — os dois últimos dígitos são sempre centavos, em qualquer direção
 * da conversão.
 */
class MoedaTextFormatterTest {

    @ParameterizedTest
    @CsvSource({
            "'',          0.00",
            "'0,00',      0.00",
            "'4',         0.04",
            "'49',        0.49",
            "'499',       4.99",
            "'4990',     49.90",
            "'49,90',    49.90",
            "'1.234,56', 1234.56",
            "'R$ 19,90', 19.90"
    })
    void leOsDoisUltimosDigitosComoCentavos(String digitado, BigDecimal esperado) {
        assertEquals(0, esperado.compareTo(MoedaTextFormatter.valorDe(digitado)),
                "texto digitado: '" + digitado + "'");
    }

    @ParameterizedTest
    @CsvSource({
            "0.00,     '0,00'",
            "0.04,     '0,04'",
            "49.9,     '49,90'",
            "49.90,    '49,90'",
            "1234.56,  '1.234,56'",
            "1000000,  '1.000.000,00'"
    })
    void formataValorDoDominioComDuasCasasESeparadorDeMilhar(BigDecimal valor, String esperado) {
        assertEquals(esperado, MoedaTextFormatter.formatar(valor));
    }

    /**
     * Ida e volta tem que fechar: é o que garante que abrir um produto para
     * editar e salvar sem tocar no preço não altere o valor gravado.
     */
    @ParameterizedTest
    @CsvSource({"0.04", "4.99", "49.90", "1234.56", "999999999.99"})
    void formatarEDepoisLerDevolveOMesmoValor(BigDecimal original) {
        String exibido = MoedaTextFormatter.formatar(original);
        assertEquals(0, original.compareTo(MoedaTextFormatter.valorDe(exibido)),
                "ida e volta por '" + exibido + "'");
    }

    @Test
    void valorNuloVaiParaZeroFormatado() {
        assertEquals("0,00", MoedaTextFormatter.formatar(null));
        assertEquals("0,00", MoedaTextFormatter.zero());
    }

    /** Arredonda para 2 casas em vez de estourar — preço não tem meio centavo. */
    @Test
    void arredondaValorComMaisDeDuasCasas() {
        assertEquals("10,00", MoedaTextFormatter.formatar(new BigDecimal("9.999")));
        assertEquals("3,33", MoedaTextFormatter.formatar(new BigDecimal("3.333")));
    }

    /** Texto sem dígito nenhum não pode virar exceção no meio de um cadastro. */
    @Test
    void textoSemDigitosViraZero() {
        assertEquals(0, BigDecimal.ZERO.compareTo(MoedaTextFormatter.valorDe("abc")));
        assertEquals(0, BigDecimal.ZERO.compareTo(MoedaTextFormatter.valorDe(null)));
        assertEquals(0, BigDecimal.ZERO.compareTo(MoedaTextFormatter.valorDe("R$ ,")));
    }
}
