package br.sistema.reports;

import br.sistema.application.port.reports.ExportacaoDadosPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Exporta o banco inteiro para uma planilha .xlsx, uma aba por assunto.
 *
 * <p>Lê por SQL direto, e não pelos repositórios, pelo mesmo motivo que o
 * {@link JasperRelatorioExportAdapter}: o objetivo é despejar dados com os
 * nomes de coluna que o cliente entende, incluindo junções (nome do produto na
 * linha da venda, login do usuário na auditoria) que os repositórios de domínio
 * não expõem — nem deveriam.
 *
 * <p>As consultas são fixas no código, sem interpolação de entrada do usuário.
 */
public final class XlsxExportacaoDadosAdapter implements ExportacaoDadosPort {

    private static final Logger log = LoggerFactory.getLogger(XlsxExportacaoDadosAdapter.class);

    /**
     * O SQLite guarda timestamps como texto ISO (a instalação usa
     * {@code date_class=text}), então a conversão para data real da planilha é
     * feita aqui — senão o Excel receberia string e o cliente não conseguiria
     * ordenar nem filtrar por período.
     */
    private static final DateTimeFormatter ISO_BANCO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss[.SSS]");

    private final DataSource dataSource;

    public XlsxExportacaoDadosAdapter(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public byte[] exportarTudoXlsx() {
        XlsxWriter planilha = new XlsxWriter();
        try (Connection conexao = dataSource.getConnection()) {
            for (Consulta consulta : CONSULTAS) {
                try {
                    exportar(conexao, planilha, consulta);
                } catch (Exception e) {
                    // Uma aba que falha não pode levar a exportação inteira junto:
                    // é melhor entregar oito abas e um aviso do que nada.
                    log.warn("Falha ao exportar a aba '{}'", consulta.aba(), e);
                    planilha.novaAba(consulta.aba() + " (erro)")
                            .cabecalho("Não foi possível exportar esta aba")
                            .linha(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                }
            }
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            planilha.escrever(saida);
            return saida.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao exportar os dados para Excel: " + e.getMessage(), e);
        }
    }

    private static void exportar(Connection conexao, XlsxWriter planilha, Consulta consulta) throws Exception {
        try (Statement stmt = conexao.createStatement();
             ResultSet rs = stmt.executeQuery(consulta.sql())) {

            ResultSetMetaData meta = rs.getMetaData();
            int colunas = meta.getColumnCount();

            XlsxWriter.Aba aba = planilha.novaAba(consulta.aba());
            if (consulta.colunasMoeda().length > 0) {
                aba.colunasMoeda(consulta.colunasMoeda());
            }

            String[] titulos = new String[colunas];
            for (int i = 1; i <= colunas; i++) {
                String rotulo = meta.getColumnLabel(i);
                titulos[i - 1] = rotulo == null ? meta.getColumnName(i) : rotulo;
            }
            aba.cabecalho(titulos);

            int linhas = 0;
            while (rs.next()) {
                Object[] valores = new Object[colunas];
                for (int i = 1; i <= colunas; i++) {
                    valores[i - 1] = valorDe(rs, meta, i, consulta.colunasData());
                }
                aba.linha(valores);
                linhas++;
            }
            log.debug("Aba '{}' exportada com {} linha(s)", consulta.aba(), linhas);
        }
    }

    private static Object valorDe(ResultSet rs, ResultSetMetaData meta, int indice, String[] colunasData)
            throws Exception {
        String rotulo = meta.getColumnLabel(indice);
        Object bruto = rs.getObject(indice);
        if (bruto == null) {
            return null;
        }
        if (ehColunaData(rotulo, colunasData)) {
            LocalDateTime data = comoDataHora(bruto.toString());
            if (data != null) {
                return data;
            }
        }
        return switch (meta.getColumnType(indice)) {
            case Types.NUMERIC, Types.DECIMAL, Types.REAL, Types.FLOAT, Types.DOUBLE -> {
                BigDecimal numero = rs.getBigDecimal(indice);
                yield numero != null ? numero : bruto;
            }
            case Types.INTEGER, Types.BIGINT, Types.SMALLINT, Types.TINYINT -> rs.getLong(indice);
            default -> bruto instanceof Number ? bruto : bruto.toString();
        };
    }

    private static boolean ehColunaData(String rotulo, String[] colunasData) {
        for (String coluna : colunasData) {
            if (coluna.equalsIgnoreCase(rotulo)) {
                return true;
            }
        }
        return false;
    }

    /** Devolve {@code null} se o texto não for um timestamp reconhecível. */
    private static LocalDateTime comoDataHora(String texto) {
        String limpo = texto.trim().replace('T', ' ');
        int corte = limpo.indexOf('+');
        if (corte > 0) {
            limpo = limpo.substring(0, corte);
        }
        if (limpo.endsWith("Z")) {
            limpo = limpo.substring(0, limpo.length() - 1);
        }
        try {
            return LocalDateTime.parse(limpo, ISO_BANCO);
        } catch (DateTimeParseException primeiraTentativa) {
            try {
                return LocalDateTime.parse(limpo.replace(' ', 'T'));
            } catch (DateTimeParseException semJeito) {
                return null;
            }
        }
    }

    private record Consulta(String aba, String sql, int[] colunasMoeda, String[] colunasData) {
    }

    private static final Consulta[] CONSULTAS = {
            new Consulta("Produtos", """
                    SELECT p.codigo         AS "Código",
                           p.nome           AS "Produto",
                           p.categoria      AS "Categoria",
                           p.marca          AS "Marca",
                           p.cor            AS "Cor",
                           p.tamanho        AS "Tamanho",
                           p.codigo_barras  AS "Código de barras",
                           p.quantidade     AS "Quantidade",
                           p.preco_venda    AS "Preço de venda",
                           p.preco_custo    AS "Preço de custo",
                           p.garantia_dias  AS "Garantia (dias)",
                           p.status         AS "Situação",
                           p.ncm            AS "NCM",
                           p.cfop           AS "CFOP",
                           p.cst_icms       AS "CST/CSOSN",
                           p.criado_em      AS "Cadastrado em"
                      FROM produto p
                     ORDER BY p.nome
                    """, new int[]{8, 9}, new String[]{"Cadastrado em"}),

            new Consulta("Estoque", """
                    SELECT p.codigo             AS "Código",
                           p.nome               AS "Produto",
                           e.quantidade         AS "Em estoque",
                           e.quantidade_minima  AS "Estoque mínimo",
                           CASE WHEN e.quantidade <= e.quantidade_minima THEN 'SIM' ELSE 'não' END
                                                AS "Abaixo do mínimo",
                           p.preco_venda        AS "Preço de venda",
                           (e.quantidade * p.preco_venda) AS "Valor em estoque",
                           p.preco_custo        AS "Preço de custo",
                           CASE WHEN p.preco_custo > 0 THEN e.quantidade * p.preco_custo END
                                                AS "Valor a custo",
                           e.atualizado_em      AS "Atualizado em"
                      FROM estoque e
                      JOIN produto p ON p.id = e.produto_id
                     ORDER BY p.nome
                    """, new int[]{5, 6, 7, 8}, new String[]{"Atualizado em"}),

            new Consulta("Devoluções", """
                    SELECT d.criado_em        AS "Data",
                           v.numero           AS "Venda nº",
                           d.tipo             AS "Operação",
                           d.forma_reembolso  AS "Reembolso",
                           p.nome             AS "Produto",
                           i.quantidade       AS "Quantidade",
                           i.valor_unitario   AS "Valor unitário",
                           i.total_linha      AS "Valor devolvido",
                           u.nome             AS "Usuário",
                           d.motivo           AS "Motivo"
                      FROM item_devolucao i
                      JOIN devolucao d ON d.id = i.devolucao_id
                      JOIN venda v     ON v.id = d.venda_id
                      JOIN produto p   ON p.id = i.produto_id
                      LEFT JOIN usuario u ON u.id = d.usuario_id
                     ORDER BY d.id DESC
                    """, new int[]{6, 7}, new String[]{"Data"}),

            new Consulta("Vendas", """
                    SELECT v.numero        AS "Venda nº",
                           v.concluida_em  AS "Concluída em",
                           u.nome          AS "Vendedor",
                           v.status        AS "Situação",
                           v.subtotal      AS "Subtotal",
                           v.desconto      AS "Desconto",
                           v.total         AS "Total",
                           (SELECT COUNT(*) FROM item_venda i WHERE i.venda_id = v.id) AS "Itens",
                           (SELECT GROUP_CONCAT(pg.forma, ' + ') FROM pagamento pg WHERE pg.venda_id = v.id)
                                           AS "Formas de pagamento"
                      FROM venda v
                      LEFT JOIN usuario u ON u.id = v.usuario_id
                     ORDER BY v.numero DESC
                    """, new int[]{4, 5, 6}, new String[]{"Concluída em"}),

            new Consulta("Itens vendidos", """
                    SELECT v.numero          AS "Venda nº",
                           v.concluida_em    AS "Concluída em",
                           p.codigo          AS "Código",
                           p.nome            AS "Produto",
                           p.categoria       AS "Categoria",
                           i.quantidade      AS "Quantidade",
                           i.preco_unitario  AS "Preço unitário",
                           i.desconto_linha  AS "Desconto",
                           i.total_linha     AS "Total da linha"
                      FROM item_venda i
                      JOIN venda v   ON v.id = i.venda_id
                      JOIN produto p ON p.id = i.produto_id
                     ORDER BY v.numero DESC
                    """, new int[]{6, 7, 8}, new String[]{"Concluída em"}),

            new Consulta("Pagamentos", """
                    SELECT v.numero       AS "Venda nº",
                           pg.forma       AS "Forma",
                           pg.valor       AS "Valor",
                           pg.parcelas    AS "Parcelas",
                           pg.troco       AS "Troco",
                           pg.criado_em   AS "Registrado em"
                      FROM pagamento pg
                      JOIN venda v ON v.id = pg.venda_id
                     ORDER BY pg.id DESC
                    """, new int[]{2, 4}, new String[]{"Registrado em"}),

            new Consulta("Resumo por dia", """
                    SELECT DATE(v.concluida_em) AS "Dia",
                           COUNT(*)             AS "Nº de vendas",
                           SUM(v.total)         AS "Total do dia",
                           AVG(v.total)         AS "Ticket médio"
                      FROM venda v
                     WHERE v.status = 'CONCLUIDA' AND v.concluida_em IS NOT NULL
                     GROUP BY DATE(v.concluida_em)
                     ORDER BY DATE(v.concluida_em) DESC
                    """, new int[]{2, 3}, new String[]{}),

            new Consulta("Notas fiscais", """
                    SELECT n.numero                 AS "Nota nº",
                           n.serie                  AS "Série",
                           v.numero                 AS "Venda nº",
                           n.status                 AS "Situação",
                           n.ambiente                AS "Ambiente",
                           n.chave_acesso           AS "Chave de acesso",
                           n.protocolo_autorizacao  AS "Protocolo",
                           n.motivo_rejeicao        AS "Motivo da rejeição",
                           v.total                  AS "Valor",
                           n.emitida_em             AS "Emitida em"
                      FROM nota_fiscal n
                      JOIN venda v ON v.id = n.venda_id
                     ORDER BY n.id DESC
                    """, new int[]{8}, new String[]{"Emitida em"}),

            new Consulta("Movimentações", """
                    SELECT m.criado_em   AS "Data",
                           p.codigo      AS "Código",
                           p.nome        AS "Produto",
                           m.tipo        AS "Tipo",
                           m.quantidade  AS "Quantidade",
                           u.nome        AS "Usuário",
                           m.observacao  AS "Observação"
                      FROM movimentacao m
                      JOIN produto p ON p.id = m.produto_id
                      LEFT JOIN usuario u ON u.id = m.usuario_id
                     ORDER BY m.id DESC
                    """, new int[]{}, new String[]{"Data"}),

            new Consulta("Auditoria", """
                    SELECT l.criado_em  AS "Data",
                           u.login      AS "Usuário",
                           l.acao       AS "Ação",
                           l.entidade   AS "Entidade",
                           l.resultado  AS "Resultado",
                           l.detalhes   AS "Detalhes"
                      FROM log_auditoria l
                      LEFT JOIN usuario u ON u.id = l.usuario_id
                     ORDER BY l.id DESC
                    """, new int[]{}, new String[]{"Data"}),
    };
}
