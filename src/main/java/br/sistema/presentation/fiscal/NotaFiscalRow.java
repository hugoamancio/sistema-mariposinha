package br.sistema.presentation.fiscal;

import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.domain.model.fiscal.StatusNotaFiscal;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class NotaFiscalRow {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private final long id;
    private final long vendaId;
    private final StringProperty vendaNumero = new SimpleStringProperty();
    private final StringProperty numero = new SimpleStringProperty();
    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty emitidaEm = new SimpleStringProperty();
    private final StringProperty chave = new SimpleStringProperty();

    public NotaFiscalRow(NotaFiscal nota, long vendaNumero) {
        this.id = nota.id();
        this.vendaId = nota.vendaId();
        this.vendaNumero.set(String.valueOf(vendaNumero));
        this.numero.set(nota.numero());
        this.status.set(nota.status().name());
        this.emitidaEm.set(nota.emitidaEm().map(FMT::format).orElse("-"));
        String chaveFull = nota.chaveAcesso().orElse("-");
        this.chave.set(chaveFull.length() > 12 ? chaveFull.substring(0, 12) + "…" : chaveFull);
    }

    public long id() {
        return id;
    }

    public long vendaId() {
        return vendaId;
    }

    public StatusNotaFiscal statusEnum() {
        return StatusNotaFiscal.valueOf(status.get());
    }

    public StringProperty vendaNumeroProperty() {
        return vendaNumero;
    }

    public StringProperty numeroProperty() {
        return numero;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty emitidaEmProperty() {
        return emitidaEm;
    }

    public StringProperty chaveProperty() {
        return chave;
    }
}
