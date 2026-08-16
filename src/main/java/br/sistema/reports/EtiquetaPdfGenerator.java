package br.sistema.reports;

import br.sistema.application.port.impressao.DadosEtiquetaImpressao;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/**
 * Gera um PDF de etiquetas (código, código de barras, nome do produto e preço)
 * pronto para impressão. Usa OpenPDF (já disponível via JasperReports) e reaproveita
 * o PNG do código de barras produzido pelo {@code EtiquetaService}.
 */
public final class EtiquetaPdfGenerator {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
    // 2 colunas: etiquetas mais largas, deixando o código de barras maior e com
    // mais espaço em branco ao redor (melhor leitura).
    private static final int COLUNAS = 2;

    private EtiquetaPdfGenerator() {
    }

    /** Gera o PDF diretamente em um arquivo. */
    public static void gerar(List<DadosEtiquetaImpressao> etiquetas, Path destino) {
        try (OutputStream out = Files.newOutputStream(destino)) {
            gerar(etiquetas, out);
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao escrever PDF de etiquetas: " + e.getMessage(), e);
        }
    }

    public static void gerar(List<DadosEtiquetaImpressao> etiquetas, OutputStream out) {
        if (etiquetas == null || etiquetas.isEmpty()) {
            throw new IllegalArgumentException("Nenhuma etiqueta para gerar o PDF");
        }
        Document doc = new Document(PageSize.A4, 28, 28, 28, 28);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
            Font corpo = FontFactory.getFont(FontFactory.HELVETICA, 8);
            Font codigo = FontFactory.getFont(FontFactory.COURIER, 9);
            Font preco = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);

            PdfPTable table = new PdfPTable(COLUNAS);
            table.setWidthPercentage(100);
            table.getDefaultCell().setBorder(Rectangle.NO_BORDER);

            for (DadosEtiquetaImpressao dados : etiquetas) {
                table.addCell(montarCelula(dados, titulo, corpo, codigo, preco));
            }
            // Completa a última linha com células vazias para manter o grid alinhado.
            int resto = etiquetas.size() % COLUNAS;
            if (resto != 0) {
                for (int i = resto; i < COLUNAS; i++) {
                    PdfPCell vazia = new PdfPCell();
                    vazia.setBorder(Rectangle.NO_BORDER);
                    table.addCell(vazia);
                }
            }
            doc.add(table);
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("Falha ao gerar PDF de etiquetas: " + e.getMessage(), e);
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
    }

    private static PdfPCell montarCelula(
            DadosEtiquetaImpressao dados, Font titulo, Font corpo, Font codigo, Font preco)
            throws IOException {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.BOX);
        cell.setBorderColor(java.awt.Color.LIGHT_GRAY);
        cell.setPadding(16);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);

        Paragraph nome = new Paragraph(safe(dados.nomeProduto()), titulo);
        nome.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(nome);

        Paragraph codProduto = new Paragraph("Cód: " + safe(dados.codigoProduto()), corpo);
        codProduto.setAlignment(Element.ALIGN_CENTER);
        codProduto.setSpacingAfter(10);
        cell.addElement(codProduto);

        if (dados.barcodePng() != null && dados.barcodePng().length > 0) {
            Image barcode = Image.getInstance(dados.barcodePng());
            // Maior e proporcional: barras mais grossas, sem esmagar um código longo.
            barcode.scaleToFit(230, 70);
            barcode.setAlignment(Image.ALIGN_CENTER);
            // Espaço em branco acima e abaixo, isolando o código de qualquer texto/borda.
            barcode.setSpacingBefore(6);
            barcode.setSpacingAfter(10);
            cell.addElement(barcode);
        }

        BigDecimal valor = dados.precoVenda() != null ? dados.precoVenda() : BigDecimal.ZERO;
        Paragraph precoP = new Paragraph(BRL.format(valor), preco);
        precoP.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(precoP);

        return cell;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
