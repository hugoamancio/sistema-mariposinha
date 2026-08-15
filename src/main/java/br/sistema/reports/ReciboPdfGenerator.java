package br.sistema.reports;

import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Pagamento;
import br.sistema.domain.model.venda.Venda;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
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
 * Gera o recibo de uma venda concluída em PDF (OpenPDF). Somente formatação —
 * nenhuma regra de negócio; recebe a venda já concluída.
 */
public final class ReciboPdfGenerator {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
    private static final DateTimeFormatter DATA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    private ReciboPdfGenerator() {
    }

    /** Formato de cupom estreito (80mm) típico de PDV. */
    private static final Rectangle CUPOM = new Rectangle(226, 640);

    public static void gerar(Venda venda, LongFunction<String> nomeProduto, Path destino) {
        try (OutputStream out = Files.newOutputStream(destino)) {
            gerar(venda, nomeProduto, out);
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao escrever recibo PDF: " + e.getMessage(), e);
        }
    }

    public static void gerar(Venda venda, LongFunction<String> nomeProduto, OutputStream out) {
        Document doc = new Document(CUPOM, 14, 14, 14, 14);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font tituloFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 8);
            Font negrito = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
            Font pequena = FontFactory.getFont(FontFactory.HELVETICA, 7);

            Paragraph titulo = new Paragraph("Sistema Loja", tituloFont);
            titulo.setAlignment(Element.ALIGN_CENTER);
            doc.add(titulo);

            Paragraph subt = new Paragraph("RECIBO DE VENDA", negrito);
            subt.setAlignment(Element.ALIGN_CENTER);
            doc.add(subt);

            Paragraph info = new Paragraph(
                    "Venda #" + venda.numero() + "\n"
                            + DATA.format(venda.concluidaEm().orElse(venda.criadoEm())), pequena);
            info.setAlignment(Element.ALIGN_CENTER);
            info.setSpacingAfter(6);
            doc.add(info);

            doc.add(linha());

            PdfPTable itens = new PdfPTable(new float[]{5, 1.4f, 2.4f});
            itens.setWidthPercentage(100);
            cabecalho(itens, normal);
            for (ItemVenda item : venda.itens()) {
                String nome = nomeProduto != null ? nomeProduto.apply(item.produtoId()) : ("Produto " + item.produtoId());
                celulaEsq(itens, nome + "\n" + item.quantidade() + " x " + BRL.format(item.precoUnitario()), normal);
                celulaCentro(itens, String.valueOf(item.quantidade()), normal);
                celulaDir(itens, BRL.format(item.totalLinha()), normal);
            }
            doc.add(itens);

            doc.add(linha());

            doc.add(totalLinha("Subtotal", BRL.format(venda.subtotal()), normal));
            if (venda.desconto() != null && venda.desconto().signum() > 0) {
                doc.add(totalLinha("Desconto", "- " + BRL.format(venda.desconto()), normal));
            }
            doc.add(totalLinha("TOTAL", BRL.format(venda.total()), negrito));

            if (!venda.pagamentos().isEmpty()) {
                doc.add(linha());
                Paragraph pgTit = new Paragraph("Pagamento", negrito);
                doc.add(pgTit);
                for (Pagamento p : venda.pagamentos()) {
                    String txt = p.forma().name() + "  " + BRL.format(p.valor());
                    if (p.troco() != null && p.troco().signum() > 0) {
                        txt += "  (troco " + BRL.format(p.troco()) + ")";
                    }
                    doc.add(new Paragraph(txt, normal));
                }
            }

            doc.add(linha());
            Paragraph rodape = new Paragraph("Obrigado pela preferência!", pequena);
            rodape.setAlignment(Element.ALIGN_CENTER);
            rodape.setSpacingBefore(6);
            doc.add(rodape);
        } catch (DocumentException e) {
            throw new IllegalStateException("Falha ao gerar recibo PDF: " + e.getMessage(), e);
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
    }

    private static void cabecalho(PdfPTable t, Font font) {
        celulaEsq(t, "Item", font);
        celulaCentro(t, "Qtd", font);
        celulaDir(t, "Total", font);
    }

    private static void celulaEsq(PdfPTable t, String texto, Font font) {
        t.addCell(cell(texto, font, Element.ALIGN_LEFT));
    }

    private static void celulaCentro(PdfPTable t, String texto, Font font) {
        t.addCell(cell(texto, font, Element.ALIGN_CENTER));
    }

    private static void celulaDir(PdfPTable t, String texto, Font font) {
        t.addCell(cell(texto, font, Element.ALIGN_RIGHT));
    }

    private static PdfPCell cell(String texto, Font font, int align) {
        PdfPCell c = new PdfPCell(new Phrase(texto, font));
        c.setBorder(Rectangle.NO_BORDER);
        c.setHorizontalAlignment(align);
        c.setPaddingBottom(3);
        return c;
    }

    private static Paragraph totalLinha(String rotulo, String valor, Font font) {
        Paragraph p = new Paragraph(rotulo + ":  " + valor, font);
        p.setAlignment(Element.ALIGN_RIGHT);
        return p;
    }

    private static Paragraph linha() {
        Paragraph p = new Paragraph("--------------------------------",
                FontFactory.getFont(FontFactory.COURIER, 7));
        p.setAlignment(Element.ALIGN_CENTER);
        return p;
    }
}
