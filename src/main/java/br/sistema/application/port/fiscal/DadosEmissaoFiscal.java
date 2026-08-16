package br.sistema.application.port.fiscal;

import br.sistema.domain.model.fiscal.DadosFiscaisProduto;
import br.sistema.domain.model.fiscal.DestinatarioNota;
import br.sistema.domain.model.fiscal.Emitente;
import br.sistema.domain.model.venda.FormaPagamento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Tudo que um emissor precisa para montar a nota, sem que ele precise consultar
 * o banco.
 *
 * <p>A versão original carregava só venda, total e linhas — suficiente para um
 * emissor simulado, insuficiente para qualquer emissão real: faltavam o
 * emitente, o destinatário, a classificação fiscal de cada item e as formas de
 * pagamento, que a SEFAZ exige discriminadas por código.
 *
 * <p>O construtor reduzido continua válido e produz uma emissão sem emitente
 * configurado — usado pelo emissor simulado e pelos testes.
 */
public record DadosEmissaoFiscal(
        Long vendaId,
        long numeroVenda,
        String numeroNota,
        Optional<String> serie,
        BigDecimal totalVenda,
        Instant dataEmissao,
        List<LinhaEmissaoFiscal> linhas,
        Emitente emitente,
        DestinatarioNota destinatario,
        List<PagamentoEmissaoFiscal> pagamentos
) {

    public DadosEmissaoFiscal {
        linhas = linhas == null ? List.of() : List.copyOf(linhas);
        pagamentos = pagamentos == null ? List.of() : List.copyOf(pagamentos);
        emitente = emitente == null ? Emitente.naoConfigurado() : emitente;
        destinatario = destinatario == null ? DestinatarioNota.naoIdentificado() : destinatario;
    }

    /** Forma reduzida, sem emitente, destinatário nem pagamentos. */
    public DadosEmissaoFiscal(
            Long vendaId,
            long numeroVenda,
            String numeroNota,
            Optional<String> serie,
            BigDecimal totalVenda,
            Instant dataEmissao,
            List<LinhaEmissaoFiscal> linhas
    ) {
        this(vendaId, numeroVenda, numeroNota, serie, totalVenda, dataEmissao, linhas,
                Emitente.naoConfigurado(), DestinatarioNota.naoIdentificado(), List.of());
    }

    /**
     * Um item da nota, com a classificação fiscal que a SEFAZ exige por linha.
     *
     * <p>{@code dadosFiscais} vem do cadastro do produto; quando está vazio a
     * emissão real não é possível — ver {@link DadosFiscaisProduto#completoParaEmissao()}.
     */
    public record LinhaEmissaoFiscal(
            String produtoCodigo,
            String descricao,
            int quantidade,
            BigDecimal valorLinha,
            BigDecimal valorUnitario,
            DadosFiscaisProduto dadosFiscais
    ) {

        public LinhaEmissaoFiscal {
            dadosFiscais = dadosFiscais == null ? DadosFiscaisProduto.vazio() : dadosFiscais;
            valorUnitario = valorUnitario == null ? BigDecimal.ZERO : valorUnitario;
        }

        /** Forma reduzida, sem classificação fiscal. */
        public LinhaEmissaoFiscal(
                String produtoCodigo,
                String descricao,
                int quantidade,
                BigDecimal valorLinha
        ) {
            this(produtoCodigo, descricao, quantidade, valorLinha,
                    BigDecimal.ZERO, DadosFiscaisProduto.vazio());
        }
    }

    /**
     * Uma forma de pagamento da venda.
     *
     * <p>O {@code codigoSefaz} ({@code tPag} do layout) é o que vai no XML —
     * "DINHEIRO" não significa nada para a SEFAZ, "01" sim. A tradução fica aqui
     * para que o adaptador não precise conhecer o enum interno do sistema.
     */
    public record PagamentoEmissaoFiscal(
            FormaPagamento forma,
            String codigoSefaz,
            BigDecimal valor,
            BigDecimal troco,
            int parcelas
    ) {
    }
}
