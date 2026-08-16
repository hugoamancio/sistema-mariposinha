package br.sistema.reports;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Confere a estrutura do .xlsx gerado.
 *
 * <p>Sem uma biblioteca de planilha por trás, é este teste que responde se o
 * arquivo abre no Excel: as partes obrigatórias existem, as relações apontam
 * para as abas certas e o conteúdo está escapado. Um XML malformado aqui vira
 * "arquivo corrompido" na mão do cliente, sem sintoma antes disso.
 */
class XlsxWriterTest {

    @Test
    void geraTodasAsPartesObrigatoriasDoFormato() throws Exception {
        XlsxWriter planilha = new XlsxWriter();
        planilha.novaAba("Produtos").cabecalho("Nome", "Preço").linha("Camiseta", new BigDecimal("49.90"));

        Map<String, String> partes = descompactar(escrever(planilha));

        assertTrue(partes.containsKey("[Content_Types].xml"));
        assertTrue(partes.containsKey("_rels/.rels"));
        assertTrue(partes.containsKey("xl/workbook.xml"));
        assertTrue(partes.containsKey("xl/_rels/workbook.xml.rels"));
        assertTrue(partes.containsKey("xl/styles.xml"));
        assertTrue(partes.containsKey("xl/worksheets/sheet1.xml"));
    }

    @Test
    void cadaAbaGeraSeuArquivoEsuaRelacao() throws Exception {
        XlsxWriter planilha = new XlsxWriter();
        planilha.novaAba("Produtos").linha("a");
        planilha.novaAba("Vendas").linha("b");
        planilha.novaAba("Estoque").linha("c");

        Map<String, String> partes = descompactar(escrever(planilha));

        assertTrue(partes.containsKey("xl/worksheets/sheet3.xml"));
        String workbook = partes.get("xl/workbook.xml");
        assertTrue(workbook.contains("name=\"Produtos\""));
        assertTrue(workbook.contains("name=\"Vendas\""));
        assertTrue(workbook.contains("name=\"Estoque\""));

        // Cada aba precisa de um rId; o styles.xml usa o seguinte. Se o número
        // de relações não bater com o de abas, o Excel recusa o arquivo.
        String rels = partes.get("xl/_rels/workbook.xml.rels");
        assertTrue(rels.contains("worksheets/sheet1.xml"));
        assertTrue(rels.contains("worksheets/sheet3.xml"));
        assertTrue(rels.contains("Target=\"styles.xml\""));
        assertEquals(4, contarOcorrencias(rels, "<Relationship "), "3 abas + styles");
    }

    @Test
    void numerosSaemComoNumeroETextoComoTextoInline() throws Exception {
        XlsxWriter planilha = new XlsxWriter();
        planilha.novaAba("Teste").linha("Camiseta", new BigDecimal("49.90"), 7);

        String aba = descompactar(escrever(planilha)).get("xl/worksheets/sheet1.xml");

        assertTrue(aba.contains("<v>49.90</v>"), "BigDecimal deve virar número");
        assertTrue(aba.contains("<v>7</v>"), "inteiro deve virar número");
        assertTrue(aba.contains("t=\"inlineStr\""), "texto deve ser string inline");
        assertTrue(aba.contains("<t xml:space=\"preserve\">Camiseta</t>"));
    }

    /** Data vira número de série do Excel — é o que permite ordenar e filtrar. */
    @Test
    void datasViramSerialNumericoDoExcel() throws Exception {
        XlsxWriter planilha = new XlsxWriter();
        planilha.novaAba("Datas").linha(LocalDate.of(2024, 1, 1), LocalDateTime.of(2024, 1, 1, 12, 0));

        String aba = descompactar(escrever(planilha)).get("xl/worksheets/sheet1.xml");

        // 2024-01-01 é o dia 45292 na contagem do Excel; meio-dia soma 0,5.
        assertTrue(aba.contains("<v>45292</v>"), "data pura: " + aba);
        assertTrue(aba.contains("<v>45292.5</v>"), "data com hora: " + aba);
    }

    @Test
    void escapaCaracteresQueQuebrariamOXml() throws Exception {
        XlsxWriter planilha = new XlsxWriter();
        planilha.novaAba("Teste").linha("Calça & Blusa <P> \"promo\"");

        String aba = descompactar(escrever(planilha)).get("xl/worksheets/sheet1.xml");

        assertTrue(aba.contains("&amp;"));
        assertTrue(aba.contains("&lt;P&gt;"));
        assertFalse(aba.contains("<P>"), "o < do texto não pode virar tag");
    }

    /** Nome de aba repetido corrompe a pasta de trabalho; tem que ser desduplicado. */
    @Test
    void desduplicaNomeDeAbaRepetido() throws Exception {
        XlsxWriter planilha = new XlsxWriter();
        planilha.novaAba("Vendas").linha("a");
        planilha.novaAba("Vendas").linha("b");

        String workbook = descompactar(escrever(planilha)).get("xl/workbook.xml");

        assertTrue(workbook.contains("name=\"Vendas\""));
        assertTrue(workbook.contains("name=\"Vendas (2)\""), workbook);
    }

    @Test
    void limitaNomeDeAbaAoMaximoDoExcelERemoveCaracteresProibidos() throws Exception {
        XlsxWriter planilha = new XlsxWriter();
        planilha.novaAba("Aba/com:caracteres*proibidos[e]muito longa demais").linha("x");

        String workbook = descompactar(escrever(planilha)).get("xl/workbook.xml");

        String nome = workbook.replaceAll("(?s).*name=\"([^\"]*)\".*", "$1");
        assertTrue(nome.length() <= 31, "nome tem " + nome.length() + " caracteres: " + nome);
        assertFalse(nome.matches(".*[\\[\\]:*?/\\\\].*"), "sobrou caractere proibido: " + nome);
    }

    /** Pasta sem aba nenhuma é arquivo inválido — precisa sair algo abrível. */
    @Test
    void planilhaSemAbasGeraArquivoValido() throws Exception {
        Map<String, String> partes = descompactar(escrever(new XlsxWriter()));

        assertTrue(partes.containsKey("xl/worksheets/sheet1.xml"));
        assertTrue(partes.get("xl/workbook.xml").contains("<sheet "));
    }

    @Test
    void celulaNulaNaoGeraCelulaNoXml() throws Exception {
        XlsxWriter planilha = new XlsxWriter();
        planilha.novaAba("Teste").linha("a", null, "c");

        String aba = descompactar(escrever(planilha)).get("xl/worksheets/sheet1.xml");

        assertEquals(2, contarOcorrencias(aba, "<c r="), "só as duas células preenchidas");
        assertTrue(aba.contains("r=\"C1\""), "a terceira coluna mantém a posição C");
    }

    // ------------------------------------------------------------------ apoio

    private static byte[] escrever(XlsxWriter planilha) throws Exception {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        planilha.escrever(saida);
        return saida.toByteArray();
    }

    private static Map<String, String> descompactar(byte[] xlsx) throws Exception {
        Map<String, String> partes = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(xlsx))) {
            ZipEntry entrada;
            while ((entrada = zip.getNextEntry()) != null) {
                partes.put(entrada.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return partes;
    }

    private static int contarOcorrencias(String texto, String trecho) {
        int total = 0;
        int posicao = texto.indexOf(trecho);
        while (posicao >= 0) {
            total++;
            posicao = texto.indexOf(trecho, posicao + trecho.length());
        }
        return total;
    }
}
