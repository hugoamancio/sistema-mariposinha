package br.sistema.domain.model.devolucao;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

/**
 * Garantia de um item vendido: prazo em dias definido no produto, contado da
 * conclusão da venda.
 *
 * <p>O vencimento é sempre <b>derivado</b> — nunca gravado por venda. Gravar
 * uma data por item duplicaria informação que já existe (data da venda + prazo
 * do produto) e as duas cópias inevitavelmente divergiriam.
 *
 * <p>A garantia aqui é <b>informativa</b>: a tela de devoluções mostra se o
 * item está no prazo, mas não bloqueia a operação fora dele. Troca por defeito
 * segue o CDC, troca por gosto segue a política da loja — quem decide é o
 * operador na frente do cliente, não uma regra fixa no código.
 */
public final class GarantiaRegras {

    private GarantiaRegras() {
    }

    /** Último dia da garantia, se a venda tem data e o produto tem prazo. */
    public static Optional<LocalDate> vencimento(
            Optional<Instant> concluidaEm, Optional<Integer> garantiaDias, ZoneId zona) {
        if (concluidaEm == null || concluidaEm.isEmpty()
                || garantiaDias == null || garantiaDias.isEmpty() || garantiaDias.get() <= 0) {
            return Optional.empty();
        }
        LocalDate inicio = LocalDate.ofInstant(concluidaEm.get(), zona);
        return Optional.of(inicio.plusDays(garantiaDias.get()));
    }

    /** {@code true} se hoje ainda está dentro do prazo (inclusive). */
    public static boolean vigente(Optional<LocalDate> vencimento, LocalDate hoje) {
        return vencimento.map(data -> !hoje.isAfter(data)).orElse(false);
    }

    /**
     * Texto pronto para a interface: "Garantia até 12/10/2026", "Garantia
     * vencida em 01/02/2026" ou "Sem garantia definida".
     */
    public static String descrever(Optional<LocalDate> vencimento, LocalDate hoje) {
        if (vencimento.isEmpty()) {
            return "Sem garantia definida";
        }
        LocalDate data = vencimento.get();
        String formatada = String.format("%02d/%02d/%04d",
                data.getDayOfMonth(), data.getMonthValue(), data.getYear());
        return hoje.isAfter(data)
                ? "Garantia vencida em " + formatada
                : "Garantia até " + formatada;
    }

    public static void validarPrazo(Integer dias) {
        if (dias != null && (dias < 0 || dias > 3650)) {
            throw new IllegalArgumentException("Garantia deve estar entre 0 e 3650 dias");
        }
    }
}
