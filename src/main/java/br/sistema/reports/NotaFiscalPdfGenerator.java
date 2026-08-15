package br.sistema.reports;

import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.domain.model.fiscal.StatusNotaFiscal;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Venda;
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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.LongFunction;

/**
 * Gera o PDF de uma nota fiscal (documento auxiliar de venda). Somente
 * formatação — recebe a nota e a venda já persistidas.
 */
public final class NotaFiscalPdfGenerator {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
    private static final DateTimeFormatter DATA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    private NotaFiscalPdfGenerator() {
    }

    public static void gerar(NotaFiscal nota, Venda venda, long vendaNumero,
                             LongFunction<String> nomeProduto, Path destino) {
        try (OutputStream out = Files.newOutputStream(destino)) {
            gerar(nota, venda, vendaNumero, nomeProduto, out);
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao escrever PDF da nota: " + e.getMessage(), e);
        }
    }

    public static void gerar(NotaFiscal nota, Venda venda, long vendaNumero,
                             LongFunction<String> nomeProduto, OutputStream out) {
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
            Font sub = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            Font rotulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 9);
            Font pequena = FontFactory.getFont(FontFactory.HELVETICA, 8);

            Paragraph cab = new Paragraph("Sistema Loja", titulo);
            cab.setAlignment(Element.ALIGN_CENTER);
            doc.add(cab);
            Paragraph t = new Paragraph("Documento Auxiliar de Venda — Nota Fiscal", sub);
            t.setAlignment(Element.ALIGN_CENTER);
            t.setSpacingAfter(12);
            doc.add(t);

            // Bloco de dados da nota
            PdfPTable cabecalho = new PdfPTable(new float[]{1, 1});
            cabecalho.setWidthPercentage(100);
            campo(cabecalho, "Nota", nota.numero() + "  (série " + nota.serie() + ")", rotulo, normal);
            campo(cabecalho, "Situação", situacao(nota.status()), rotulo, normal);
            campo(cabecalho, "Venda", "#" + vendaNumero, rotulo, normal);
            campo(cabecalho, "Emitida em",
                    nota.emitidaEm().map(DATA::format).orElse("—"), rotulo, normal);
            campo(cabecalho, "Chave de acesso", nota.chaveAcesso().orElse("—"), rotulo, normal);
            campo(cabecalho, "Gerada em", DATA.format(nota.criadoEm()), rotulo, normal);
            doc.add(cabecalho);

            doc.add(espaco());

            // Itens (quando a venda estiver disponível)
            if (venda != null && !venda.itens().isEmpty()) {
                PdfPTable itens = new PdfPTable(new float[]{5, 1.2f, 2f, 2f});
                itens.setWidthPercentage(100);
                itens.setSpacingBefore(4);
                cabecalhoItens(itens, rotulo);
                for (ItemVenda item : venda.itens()) {
                    String nome = nomeProduto != null ? nomeProduto.apply(item.produtoId())
                            : ("Produto " + item.produtoId());
                    celula(itens, nome, normal, Element.ALIGN_LEFT);
                    celula(itens, String.valueOf(item.quantidade()), normal, Element.ALIGN_CENTER);
                    celula(itens, BRL.format(item.precoUnitario()), normal, Element.ALIGN_RIGHT);
                    celula(itens, BRL.format(item.totalLinha()), normal, Element.ALIGN_RIGHT);
                }
                doc.add(itens);

                doc.add(totalLinha("Subtotal", BRL.format(venda.subtotal()), normal));
                if (venda.desconto() != null && venda.desconto().signum() > 0) {
                    doc.add(totalLinha("Desconto", "- " + BRL.format(venda.desconto()), normal));
                }
                doc.add(totalLinha("TOTAL", BRL.format(venda.total()), sub));
            }

            Paragraph rodape = new Paragraph(
                    "Documento gerado pelo Sistema Loja. Sem validade fiscal quando a situação não for \"Autorizada\".",
                    pequena);
            rodape.setSpacingBefore(18);
            rodape.setAlignment(Element.ALIGN_CENTER);
            doc.add(rodape);
        } catch (DocumentException e) {
            throw new IllegalStateException("Falha ao gerar PDF da nota: " + e.getMessage(), e);
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
    }

    private static String situacao(StatusNotaFiscal status) {
        return switch (status) {
            case EMITIDA -> "Autorizada";
            case PENDENTE -> "Em processamento";
            case ERRO -> "Rejeitada";
            case CANCELADA -> "Cancelada";
        };
    }

    private static void campo(PdfPTable t, String rotulo, String valor, Font fRotulo, Font fValor) {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setPaddingBottom(6);
        Paragraph p = new Paragraph();
        p.add(new Phrase(rotulo + ": ", fRotulo));
        p.add(new Phrase(valor == null ? "—" : valor, fValor));
        c.addElement(p);
        t.addCell(c);
    }

    private static void cabecalhoItens(PdfPTable t, Font font) {
        celula(t, "Produto", font, Element.ALIGN_LEFT);
        celula(t, "Qtd", font, Element.ALIGN_CENTER);
        celula(t, "Unit.", font, Element.ALIGN_RIGHT);
        celula(t, "Total", font, Element.ALIGN_RIGHT);
    }

    private static void celula(PdfPTable t, String texto, Font font, int align) {
        PdfPCell c = new PdfPCell(new Phrase(texto, font));
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColor(java.awt.Color.LIGHT_GRAY);
        c.setHorizontalAlignment(align);
        c.setPadding(5);
        t.addCell(c);
    }

    private static Paragraph totalLinha(String rotulo, String valor, Font font) {
        Paragraph p = new Paragraph(rotulo + ":  " + valor, font);
        p.setAlignment(Element.ALIGN_RIGHT);
        return p;
    }

    private static Paragraph espaco() {
        Paragraph p = new Paragraph(" ");
        p.setSpacingAfter(4);
        return p;
    }
}
