package br.sistema.domain.model.estoque;

/**
 * Pure stock business rules (SDD §9.2). AJUSTE uses signed delta in {@code quantidade}.
 */
public final class EstoqueRegras {

    private EstoqueRegras() {
    }

    public static void validarQuantidadeMovimento(int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade do movimento deve ser maior que zero");
        }
    }

    public static int calcularSaldoApos(int saldoAtual, TipoMovimentacao tipo, int quantidade) {
        int projetado = switch (tipo) {
            case ENTRADA -> saldoAtual + quantidade;
            case SAIDA -> saldoAtual - quantidade;
            case AJUSTE -> saldoAtual + quantidade;
            case INVENTARIO -> calcularSaldoInventario(saldoAtual, quantidade);
            case TRANSFERENCIA -> throw new IllegalArgumentException(
                    "Transferência não usa calcularSaldoApos; use o serviço de estoque");
        };
        validarSaldoNaoNegativo(projetado);
        return projetado;
    }

    public static int calcularSaldoInventario(int saldoAtual, int contagemFisica) {
        validarSaldoNaoNegativo(contagemFisica);
        return contagemFisica;
    }

    public static void validarSaldoNaoNegativo(int saldoProjetado) {
        if (saldoProjetado < 0) {
            throw new IllegalArgumentException("Saldo não pode ficar negativo");
        }
    }

    public static boolean ehEstoqueBaixo(int quantidade, int quantidadeMinima) {
        return quantidade > 0 && quantidade <= quantidadeMinima;
    }

    public static boolean ehSemEstoque(int quantidade) {
        return quantidade == 0;
    }

    public static int calcularDivergenciaInventario(int saldoSistema, int contagemFisica) {
        return contagemFisica - saldoSistema;
    }

    public static void validarTransferencia(int saldoOrigem, int quantidade) {
        validarQuantidadeMovimento(quantidade);
        validarSaldoNaoNegativo(saldoOrigem - quantidade);
    }
}
