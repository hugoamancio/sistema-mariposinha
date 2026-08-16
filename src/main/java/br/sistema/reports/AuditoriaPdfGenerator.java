package br.sistema.reports;

import br.sistema.application.dto.PagamentoFormaResumo;
import br.sistema.application.dto.ProdutoRankingLinha;
import br.sistema.application.dto.VendaResumoLinha;
import br.sistema.application.service.DashboardService.FechamentoDiario;
import br.sistema.application.service.DashboardService.TotalDiarioVendas;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * PDFs da tela de Auditoria: o fechamento de um dia e o consolidado de um
 * período.
 *
 * <p>São dois documentos com propósitos distintos. O <b>diário</b> é o papel que
 * se confere ao fechar o caixa — venda por venda, quanto entrou em cada forma de
 * pagamento, o que saiu do estoque. O <b>do período</b> é a visão de cima: uma
 * linha por dia, para comparar semanas e enxergar tendência.
 *
 * <p>Só formata; todos os números chegam prontos do serviço.
 */
public final class AuditoriaPdfGenerator {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_EXTENSA =
            DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"));
    private static final DateTimeFormatter HORA =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter GERADO_EM =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm").withZone(ZoneId.systemDefault());

    private static final Color CINZA_CLARO = new Color(0xE5, 0xE5, 0xEA);
    private static final Color CINZA_FUNDO = new Color(0xF5, 0xF5, 0xF7);

    private AuditoriaPdfGenerator() {
    }

    // ------------------------------------------------------------- diário

    public static void gerarFechamentoDiario(FechamentoDiario fechamento, Path destino) {
        escrever(destino, out -> gerarFechamentoDiario(fechamento, out));
    }

    public static void gerarFechamentoDiario(FechamentoDiario fechamento, OutputStream out) {
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            cabecalho(doc, "Fechamento do dia",
                    capitalizar(DATA_EXTENSA.format(fechamento.dia())));

            // Indicadores do dia, antes do detalhe: quem abre este PDF quer
            // primeiro saber quanto deu, e só depois de onde veio.
            PdfPTable resumo = new PdfPTable(new float[]{1, 1, 1, 1});
            resumo.setWidthPercentage(100);
            resumo.setSpacingAfter(16);
            indicador(resumo, "Vendas", String.valueOf(fechamento.quantidadeVendas()));
            indicador(resumo, "Total do dia", BRL.format(fechamento.total()));
            indicador(resumo, "Ticket médio", BRL.format(fechamento.ticketMedio()));
            indicador(resumo, "Peças vendidas", String.valueOf(fechamento.unidadesVendidas()));
            doc.add(resumo);

            secao(doc, "Entradas por forma de pagamento");
            if (fechamento.pagamentosPorForma().isEmpty()) {
                doc.add(vazio("Nenhum pagamento registrado neste dia."));
            } else {
                PdfPTable formas = new PdfPTable(new float[]{3, 1.5f, 2});
                formas.setWidthPercentage(100);
                formas.setSpacingAfter(16);
                cabecalhoTabela(formas, "Forma", "Qtd.", "Valor");
                BigDecimal somaFormas = BigDecimal.ZERO;
                for (PagamentoFormaResumo forma : fechamento.pagamentosPorForma()) {
                    celula(formas, rotuloForma(forma.forma()), Element.ALIGN_LEFT);
                    celula(formas, String.valueOf(forma.quantidade()), Element.ALIGN_CENTER);
                    celula(formas, BRL.format(forma.valorTotal()), Element.ALIGN_RIGHT);
                    somaFormas = somaFormas.add(forma.valorTotal());
                }
                totalizador(formas, "Total recebido", BRL.format(somaFormas), 3);
                doc.add(formas);
            }

            secao(doc, "Vendas do dia");
            if (fechamento.vendas().isEmpty()) {
                doc.add(vazio("Nenhuma venda concluída neste dia."));
            } else {
                PdfPTable vendas = new PdfPTable(new float[]{1.2f, 1.2f, 3, 2});
                vendas.setWidthPercentage(100);
                vendas.setSpacingAfter(16);
                cabecalhoTabela(vendas, "Venda", "Hora", "Vendedor", "Valor");
                for (VendaResumoLinha venda : ordenadasPorHora(fechamento.vendas())) {
                    celula(vendas, "#" + venda.numero(), Element.ALIGN_LEFT);
                    celula(vendas, venda.concluidaEm() == null ? "—" : HORA.format(venda.concluidaEm()),
                            Element.ALIGN_CENTER);
                    celula(vendas, venda.vendedorNome() == null ? "—" : venda.vendedorNome(),
                            Element.ALIGN_LEFT);
                    celula(vendas, BRL.format(venda.total()), Element.ALIGN_RIGHT);
                }
                totalizador(vendas, "Total do dia", BRL.format(fechamento.total()), 4);
                doc.add(vendas);
                if (fechamento.listaTruncada()) {
                    doc.add(nota("A lista foi limitada às vendas mais recentes do dia. "
                            + "Os totais acima consideram o dia inteiro."));
                }
            }

            // Devoluções ao lado das vendas: fechar o caixa olhando só a entrada
            // esconderia o dinheiro que saiu pela porta das trocas.
            if (fechamento.devolucoesQuantidade() > 0) {
                secao(doc, "Devoluções e trocas");
                PdfPTable devolucoes = new PdfPTable(new float[]{3, 1.5f, 2});
                devolucoes.setWidthPercentage(100);
                devolucoes.setSpacingAfter(16);
                cabecalhoTabela(devolucoes, "", "Qtd.", "Valor");
                celula(devolucoes, "Devoluções/trocas do dia", Element.ALIGN_LEFT);
                celula(devolucoes, String.valueOf(fechamento.devolucoesQuantidade()), Element.ALIGN_CENTER);
                celula(devolucoes, "- " + BRL.format(fechamento.devolucoesValor()), Element.ALIGN_RIGHT);
                totalizador(devolucoes, "Total líquido do dia (vendas − devoluções)",
                        BRL.format(fechamento.totalLiquido()), 3);
                doc.add(devolucoes);
            }

            if (!fechamento.produtos().isEmpty()) {
                secao(doc, "Produtos vendidos");
                PdfPTable produtos = new PdfPTable(new float[]{4, 1.2f, 2});
                produtos.setWidthPercentage(100);
                cabecalhoTabela(produtos, "Produto", "Qtd.", "Valor");
                for (ProdutoRankingLinha produto : fechamento.produtos()) {
                    celula(produtos, produto.nome(), Element.ALIGN_LEFT);
                    celula(produtos, String.valueOf(produto.quantidadeVendida()), Element.ALIGN_CENTER);
                    celula(produtos, BRL.format(produto.valorTotal()), Element.ALIGN_RIGHT);
                }
                doc.add(produtos);
            }

            rodape(doc);
        } catch (DocumentException e) {
            throw new IllegalStateException("Falha ao gerar o PDF do dia: " + e.getMessage(), e);
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
    }

    // ------------------------------------------------------------- período

    public static void gerarResumoPeriodo(
            LocalDate inicio, LocalDate fim, List<TotalDiarioVendas> dias, Path destino) {
        escrever(destino, out -> gerarResumoPeriodo(inicio, fim, dias, out));
    }

    public static void gerarResumoPeriodo(
            LocalDate inicio, LocalDate fim, List<TotalDiarioVendas> dias, OutputStream out) {
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            cabecalho(doc, "Vendas por dia",
                    "Período de " + DATA.format(inicio) + " a " + DATA.format(fim));

            BigDecimal total = BigDecimal.ZERO;
            long vendas = 0;
            for (TotalDiarioVendas dia : dias) {
                total = total.add(dia.total());
                vendas += dia.quantidade();
            }
            BigDecimal mediaDiaria = dias.isEmpty()
                    ? BigDecimal.ZERO
                    : total.divide(BigDecimal.valueOf(dias.size()), 2, java.math.RoundingMode.HALF_UP);

            PdfPTable resumo = new PdfPTable(new float[]{1, 1, 1, 1});
            resumo.setWidthPercentage(100);
            resumo.setSpacingAfter(16);
            indicador(resumo, "Dias com venda", String.valueOf(dias.size()));
            indicador(resumo, "Vendas", String.valueOf(vendas));
            indicador(resumo, "Total do período", BRL.format(total));
            indicador(resumo, "Média por dia", BRL.format(mediaDiaria));
            doc.add(resumo);

            if (dias.isEmpty()) {
                doc.add(vazio("Nenhuma venda concluída neste período."));
            } else {
                PdfPTable tabela = new PdfPTable(new float[]{2, 1.5f, 2, 2});
                tabela.setWidthPercentage(100);
                cabecalhoTabela(tabela, "Dia", "Nº de vendas", "Total do dia", "Ticket médio");
                for (TotalDiarioVendas dia : dias) {
                    BigDecimal ticket = dia.quantidade() == 0
                            ? BigDecimal.ZERO
                            : dia.total().divide(BigDecimal.valueOf(dia.quantidade()), 2,
                                    java.math.RoundingMode.HALF_UP);
                    celula(tabela, DATA.format(dia.data()), Element.ALIGN_LEFT);
                    celula(tabela, String.valueOf(dia.quantidade()), Element.ALIGN_CENTER);
                    celula(tabela, BRL.format(dia.total()), Element.ALIGN_RIGHT);
                    celula(tabela, BRL.format(ticket), Element.ALIGN_RIGHT);
                }
                totalizador(tabela, "Total do período", BRL.format(total), 4);
                doc.add(tabela);
            }

            rodape(doc);
        } catch (DocumentException e) {
            throw new IllegalStateException("Falha ao gerar o PDF do período: " + e.getMessage(), e);
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
    }

    // ------------------------------------------------------------- montagem

    private interface EscritaPdf {
        void escrever(OutputStream out);
    }

    private static void escrever(Path destino, EscritaPdf escrita) {
        try (OutputStream out = Files.newOutputStream(destino)) {
            escrita.escrever(out);
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao escrever o PDF: " + e.getMessage(), e);
        }
    }

    private static void cabecalho(Document doc, String titulo, String subtitulo) throws DocumentException {
        Paragraph loja = new Paragraph("Sistema Loja", FontFactory.getFont(FontFactory.HELVETICA, 9));
        loja.setAlignment(Element.ALIGN_CENTER);
        doc.add(loja);

        Paragraph t = new Paragraph(titulo, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18));
        t.setAlignment(Element.ALIGN_CENTER);
        doc.add(t);

        Paragraph s = new Paragraph(subtitulo, FontFactory.getFont(FontFactory.HELVETICA, 11));
        s.setAlignment(Element.ALIGN_CENTER);
        s.setSpacingAfter(18);
        doc.add(s);
    }

    private static void secao(Document doc, String titulo) throws DocumentException {
        Paragraph p = new Paragraph(titulo, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12));
        p.setSpacingBefore(6);
        p.setSpacingAfter(6);
        doc.add(p);
    }

    private static void indicador(PdfPTable tabela, String rotulo, String valor) {
        PdfPCell celula = new PdfPCell();
        celula.setBorder(Rectangle.BOX);
        celula.setBorderColor(CINZA_CLARO);
        celula.setBackgroundColor(CINZA_FUNDO);
        celula.setPadding(10);

        Paragraph r = new Paragraph(rotulo, FontFactory.getFont(FontFactory.HELVETICA, 8, Color.DARK_GRAY));
        r.setAlignment(Element.ALIGN_CENTER);
        Paragraph v = new Paragraph(valor, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13));
        v.setAlignment(Element.ALIGN_CENTER);
        celula.addElement(r);
        celula.addElement(v);
        tabela.addCell(celula);
    }

    private static void cabecalhoTabela(PdfPTable tabela, String... titulos) {
        Font fonte = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
        for (int i = 0; i < titulos.length; i++) {
            PdfPCell celula = new PdfPCell(new Phrase(titulos[i], fonte));
            celula.setBackgroundColor(new Color(0x1D, 0x1D, 0x1F));
            celula.setPadding(6);
            celula.setBorder(Rectangle.NO_BORDER);
            celula.setHorizontalAlignment(i == 0 ? Element.ALIGN_LEFT
                    : (i == titulos.length - 1 ? Element.ALIGN_RIGHT : Element.ALIGN_CENTER));
            tabela.addCell(celula);
        }
        tabela.setHeaderRows(1);
    }

    private static void celula(PdfPTable tabela, String texto, int alinhamento) {
        PdfPCell celula = new PdfPCell(new Phrase(texto, FontFactory.getFont(FontFactory.HELVETICA, 9)));
        celula.setBorder(Rectangle.BOTTOM);
        celula.setBorderColor(CINZA_CLARO);
        celula.setHorizontalAlignment(alinhamento);
        celula.setPadding(5);
        tabela.addCell(celula);
    }

    private static void totalizador(PdfPTable tabela, String rotulo, String valor, int colunas) {
        PdfPCell rotuloCelula = new PdfPCell(
                new Phrase(rotulo, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10)));
        rotuloCelula.setColspan(colunas - 1);
        rotuloCelula.setBorder(Rectangle.TOP);
        rotuloCelula.setBorderColor(Color.DARK_GRAY);
        rotuloCelula.setHorizontalAlignment(Element.ALIGN_RIGHT);
        rotuloCelula.setPadding(6);
        tabela.addCell(rotuloCelula);

        PdfPCell valorCelula = new PdfPCell(
                new Phrase(valor, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10)));
        valorCelula.setBorder(Rectangle.TOP);
        valorCelula.setBorderColor(Color.DARK_GRAY);
        valorCelula.setHorizontalAlignment(Element.ALIGN_RIGHT);
        valorCelula.setPadding(6);
        tabela.addCell(valorCelula);
    }

    private static Paragraph vazio(String texto) {
        Paragraph p = new Paragraph(texto, FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY));
        p.setSpacingAfter(14);
        return p;
    }

    private static Paragraph nota(String texto) {
        Paragraph p = new Paragraph(texto, FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, Color.GRAY));
        p.setSpacingAfter(10);
        return p;
    }

    private static void rodape(Document doc) throws DocumentException {
        Paragraph p = new Paragraph(
                "Gerado pelo Sistema Loja em " + GERADO_EM.format(java.time.Instant.now())
                        + " · documento interno de conferência, sem valor fiscal",
                FontFactory.getFont(FontFactory.HELVETICA, 7, Color.GRAY));
        p.setAlignment(Element.ALIGN_CENTER);
        p.setSpacingBefore(24);
        doc.add(p);
    }

    /** Vendas chegam da consulta em ordem decrescente; no fechamento lê-se do começo do dia. */
    private static List<VendaResumoLinha> ordenadasPorHora(List<VendaResumoLinha> vendas) {
        return vendas.stream()
                .sorted((a, b) -> {
                    if (a.concluidaEm() == null || b.concluidaEm() == null) {
                        return Long.compare(a.numero(), b.numero());
                    }
                    return a.concluidaEm().compareTo(b.concluidaEm());
                })
                .toList();
    }

    /** "CARTAO_DEBITO" não é texto para relatório impresso. */
    private static String rotuloForma(String forma) {
        if (forma == null || forma.isBlank()) {
            return "Não informada";
        }
        return switch (forma) {
            case "DINHEIRO" -> "Dinheiro";
            case "PIX" -> "PIX";
            case "DEBITO" -> "Cartão de débito";
            case "CREDITO" -> "Cartão de crédito";
            case "VALE" -> "Vale";
            case "MISTO" -> "Misto";
            default -> capitalizar(forma.toLowerCase(Locale.ROOT).replace('_', ' '));
        };
    }

    private static String capitalizar(String texto) {
        if (texto == null || texto.isEmpty()) {
            return texto;
        }
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
