package br.sistema.presentation.venda;

import br.sistema.domain.model.venda.FormaPagamento;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public final class PagamentoLinhaRow {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));

    private final StringProperty formaExibicao = new SimpleStringProperty();
    private final ObjectProperty<BigDecimal> valorAlocado = new SimpleObjectProperty<>();
    private final ObjectProperty<BigDecimal> troco = new SimpleObjectProperty<>(BigDecimal.ZERO);
    private final IntegerProperty parcelas = new SimpleIntegerProperty(1);

    private FormaPagamento forma;
    private BigDecimal valorRecebido;

    public static PagamentoLinhaRow fromDomain(
            FormaPagamento forma,
            BigDecimal valor,
            int parcelas,
            BigDecimal troco
    ) {
        PagamentoLinhaRow row = new PagamentoLinhaRow();
        row.forma = forma;
        row.formaExibicao.set(formatForma(forma, parcelas));
        row.valorAlocado.set(valor);
        row.parcelas.set(parcelas);
        row.troco.set(troco != null ? troco : BigDecimal.ZERO);
        return row;
    }

    private static String formatForma(FormaPagamento forma, int parcelas) {
        if (forma == FormaPagamento.CREDITO && parcelas > 1) {
            return forma.name() + " (" + parcelas + "x)";
        }
        return forma.name();
    }

    public StringProperty formaExibicaoProperty() {
        return formaExibicao;
    }

    public ObjectProperty<BigDecimal> valorAlocadoProperty() {
        return valorAlocado;
    }

    public ObjectProperty<BigDecimal> trocoProperty() {
        return troco;
    }

    public IntegerProperty parcelasProperty() {
        return parcelas;
    }

    public FormaPagamento forma() {
        return forma;
    }

    public BigDecimal valorAlocado() {
        return valorAlocado.get();
    }

    public BigDecimal troco() {
        return troco.get();
    }

    public int parcelas() {
        return parcelas.get();
    }

    public BigDecimal valorRecebido() {
        return valorRecebido;
    }

    void setValorRecebido(BigDecimal valorRecebido) {
        this.valorRecebido = valorRecebido;
    }

    public String valorAlocadoFmt() {
        return valorAlocado.get() != null ? BRL.format(valorAlocado.get()) : "";
    }

    public String trocoFmt() {
        BigDecimal t = troco.get();
        return t != null && t.signum() > 0 ? BRL.format(t) : "-";
    }
}
