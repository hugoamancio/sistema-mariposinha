package br.sistema.reports;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Escreve arquivos .xlsx (Excel) sem biblioteca externa.
 *
 * <p>Um .xlsx é um ZIP com algumas partes XML — e escrever essas partes cabe em
 * uma classe. A alternativa seria Apache POI, que traz uns 15 MB de
 * dependências. Para um sistema que é instalado na máquina do cliente e cujo
 * instalador já pesa 216 MB, pagar isso para exportar planilha não se justifica:
 * o que se precisa aqui é gravar linhas, não manipular pastas de trabalho.
 *
 * <p>O que suporta: várias abas, cabeçalho fixo e destacado, autofiltro, largura
 * de coluna calculada pelo conteúdo, e os formatos que importam (texto, número,
 * moeda, data e data/hora). O que não suporta: fórmulas, gráficos, mesclagem —
 * nada disso é necessário para exportar dados.
 *
 * <p>Strings são gravadas <i>inline</i> ({@code t="inlineStr"}) em vez de irem
 * para uma tabela de strings compartilhadas. Fica um arquivo um pouco maior, mas
 * dispensa uma parte inteira do formato e o mapeamento de índices.
 */
public final class XlsxWriter {

    /** Excel conta dias a partir de 1899-12-30 (inclui o bug do ano bissexto de 1900). */
    private static final LocalDate EPOCA_EXCEL = LocalDate.of(1899, 12, 30);

    private static final int LARGURA_MIN = 10;
    private static final int LARGURA_MAX = 60;

    /** Índices em {@code cellXfs} do styles.xml gerado em {@link #stylesXml()}. */
    private static final int ESTILO_PADRAO = 0;
    private static final int ESTILO_CABECALHO = 1;
    private static final int ESTILO_MOEDA = 2;
    private static final int ESTILO_DATA_HORA = 3;
    private static final int ESTILO_DATA = 4;

    private final List<Aba> abas = new ArrayList<>();

    /**
     * Cria uma aba. O nome é ajustado ao que o Excel aceita (até 31 caracteres,
     * sem {@code []:*?/\}) e desduplicado — nome repetido corrompe o arquivo.
     */
    public Aba novaAba(String nome) {
        Aba aba = new Aba(nomeValido(nome));
        abas.add(aba);
        return aba;
    }

    public boolean vazio() {
        return abas.isEmpty();
    }

    public void escrever(OutputStream destino) throws IOException {
        if (abas.isEmpty()) {
            // Pasta sem nenhuma aba é arquivo inválido; o Excel recusa abrir.
            novaAba("Vazio").linha("Nenhum dado a exportar");
        }
        try (ZipOutputStream zip = new ZipOutputStream(destino, StandardCharsets.UTF_8)) {
            parte(zip, "[Content_Types].xml", contentTypesXml());
            parte(zip, "_rels/.rels", relsRaizXml());
            parte(zip, "xl/workbook.xml", workbookXml());
            parte(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml());
            parte(zip, "xl/styles.xml", stylesXml());
            for (int i = 0; i < abas.size(); i++) {
                parte(zip, "xl/worksheets/sheet" + (i + 1) + ".xml", abas.get(i).sheetXml());
            }
        }
    }

    private String nomeValido(String nome) {
        String limpo = (nome == null || nome.isBlank() ? "Planilha" : nome).replaceAll("[\\[\\]:*?/\\\\]", "-");
        if (limpo.length() > 31) {
            limpo = limpo.substring(0, 31);
        }
        Set<String> usados = new LinkedHashSet<>();
        for (Aba aba : abas) {
            usados.add(aba.nome);
        }
        if (!usados.contains(limpo)) {
            return limpo;
        }
        for (int i = 2; i < 100; i++) {
            String sufixo = " (" + i + ")";
            String candidato = (limpo.length() + sufixo.length() > 31
                    ? limpo.substring(0, 31 - sufixo.length()) : limpo) + sufixo;
            if (!usados.contains(candidato)) {
                return candidato;
            }
        }
        return limpo;
    }

    private static void parte(ZipOutputStream zip, String caminho, String conteudo) throws IOException {
        zip.putNextEntry(new ZipEntry(caminho));
        zip.write(conteudo.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    // ------------------------------------------------------------------- Aba

    /** Uma aba da planilha. Linhas são gravadas na ordem em que chegam. */
    public static final class Aba {

        private final String nome;
        private final List<List<Celula>> linhas = new ArrayList<>();
        private final List<Integer> larguras = new ArrayList<>();
        private final Set<Integer> colunasMoeda = new LinkedHashSet<>();
        private boolean temCabecalho;

        private Aba(String nome) {
            this.nome = nome;
        }

        /**
         * Marca colunas (base 0) que devem sair formatadas como moeda.
         * Precisa vir antes das linhas de dados.
         */
        public Aba colunasMoeda(int... indices) {
            for (int i : indices) {
                colunasMoeda.add(i);
            }
            return this;
        }

        /** Primeira linha, em negrito sobre fundo escuro, congelada ao rolar. */
        public Aba cabecalho(String... titulos) {
            List<Celula> linha = new ArrayList<>();
            for (int i = 0; i < titulos.length; i++) {
                linha.add(new Celula(titulos[i], ESTILO_CABECALHO, false));
                medir(i, titulos[i]);
            }
            linhas.add(linha);
            temCabecalho = true;
            return this;
        }

        /**
         * Uma linha de dados. O tipo de cada valor decide o formato:
         * número vira número (dá para somar no Excel), data vira data de verdade
         * (dá para ordenar e filtrar por período), o resto vira texto.
         */
        public Aba linha(Object... valores) {
            List<Celula> linha = new ArrayList<>();
            for (int i = 0; i < valores.length; i++) {
                linha.add(celulaDe(valores[i], i));
            }
            linhas.add(linha);
            return this;
        }

        private Celula celulaDe(Object valor, int coluna) {
            if (valor == null) {
                return null;
            }
            if (valor instanceof BigDecimal numero) {
                medir(coluna, numero.toPlainString());
                return new Celula(numero.toPlainString(),
                        colunasMoeda.contains(coluna) ? ESTILO_MOEDA : ESTILO_PADRAO, true);
            }
            if (valor instanceof Number numero) {
                medir(coluna, numero.toString());
                return new Celula(numero.toString(),
                        colunasMoeda.contains(coluna) ? ESTILO_MOEDA : ESTILO_PADRAO, true);
            }
            if (valor instanceof Boolean b) {
                String texto = b ? "Sim" : "Não";
                medir(coluna, texto);
                return new Celula(texto, ESTILO_PADRAO, false);
            }
            if (valor instanceof LocalDate data) {
                medir(coluna, "00/00/0000");
                return new Celula(serial(data.atStartOfDay()), ESTILO_DATA, true);
            }
            if (valor instanceof LocalDateTime dataHora) {
                medir(coluna, "00/00/0000 00:00");
                return new Celula(serial(dataHora), ESTILO_DATA_HORA, true);
            }
            if (valor instanceof Instant instante) {
                medir(coluna, "00/00/0000 00:00");
                return new Celula(serial(LocalDateTime.ofInstant(instante, ZoneId.systemDefault())),
                        ESTILO_DATA_HORA, true);
            }
            String texto = valor.toString();
            medir(coluna, texto);
            return new Celula(texto, ESTILO_PADRAO, false);
        }

        private void medir(int coluna, String texto) {
            while (larguras.size() <= coluna) {
                larguras.add(LARGURA_MIN);
            }
            int largura = Math.min(LARGURA_MAX, Math.max(LARGURA_MIN, texto.length() + 3));
            if (largura > larguras.get(coluna)) {
                larguras.set(coluna, largura);
            }
        }

        private static String serial(LocalDateTime momento) {
            long dias = ChronoUnit.DAYS.between(EPOCA_EXCEL, momento.toLocalDate());
            int segundos = momento.toLocalTime().toSecondOfDay();
            if (segundos == 0) {
                return Long.toString(dias); // meia-noite: sem fração, sem ".0" pendurado
            }
            return BigDecimal.valueOf(dias + segundos / 86400.0).toPlainString();
        }

        private String sheetXml() {
            StringBuilder sb = new StringBuilder(1024);
            sb.append("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""");

            if (temCabecalho) {
                sb.append("<sheetViews><sheetView workbookViewId=\"0\">")
                        .append("<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/>")
                        .append("</sheetView></sheetViews>");
            }

            if (!larguras.isEmpty()) {
                sb.append("<cols>");
                for (int i = 0; i < larguras.size(); i++) {
                    sb.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1)
                            .append("\" width=\"").append(larguras.get(i)).append("\" customWidth=\"1\"/>");
                }
                sb.append("</cols>");
            }

            sb.append("<sheetData>");
            for (int l = 0; l < linhas.size(); l++) {
                List<Celula> linha = linhas.get(l);
                sb.append("<row r=\"").append(l + 1).append("\">");
                for (int c = 0; c < linha.size(); c++) {
                    Celula celula = linha.get(c);
                    if (celula == null) {
                        continue; // célula vazia: simplesmente não existe no XML
                    }
                    String ref = coluna(c) + (l + 1);
                    sb.append("<c r=\"").append(ref).append("\" s=\"").append(celula.estilo).append('"');
                    if (celula.numerico) {
                        sb.append("><v>").append(celula.valor).append("</v></c>");
                    } else {
                        sb.append(" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                                .append(escapar(celula.valor)).append("</t></is></c>");
                    }
                }
                sb.append("</row>");
            }
            sb.append("</sheetData>");

            if (temCabecalho && linhas.size() > 1 && !larguras.isEmpty()) {
                sb.append("<autoFilter ref=\"A1:").append(coluna(larguras.size() - 1))
                        .append(linhas.size()).append("\"/>");
            }
            sb.append("</worksheet>");
            return sb.toString();
        }

        private record Celula(String valor, int estilo, boolean numerico) {
        }
    }

    // -------------------------------------------------------- partes fixas

    private String contentTypesXml() {
        StringBuilder sb = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                <Default Extension="xml" ContentType="application/xml"/>
                <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""");
        for (int i = 1; i <= abas.size(); i++) {
            sb.append("<Override PartName=\"/xl/worksheets/sheet").append(i)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
        }
        return sb.append("</Types>").toString();
    }

    private static String relsRaizXml() {
        return """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""";
    }

    private String workbookXml() {
        StringBuilder sb = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" \
                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""");
        for (int i = 0; i < abas.size(); i++) {
            sb.append("<sheet name=\"").append(escapar(abas.get(i).nome))
                    .append("\" sheetId=\"").append(i + 1)
                    .append("\" r:id=\"rId").append(i + 1).append("\"/>");
        }
        return sb.append("</sheets></workbook>").toString();
    }

    private String workbookRelsXml() {
        StringBuilder sb = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""");
        for (int i = 0; i < abas.size(); i++) {
            sb.append("<Relationship Id=\"rId").append(i + 1)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\"")
                    .append(" Target=\"worksheets/sheet").append(i + 1).append(".xml\"/>");
        }
        // O styles.xml precisa de um rId depois de todas as abas.
        sb.append("<Relationship Id=\"rId").append(abas.size() + 1)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\"")
                .append(" Target=\"styles.xml\"/>");
        return sb.append("</Relationships>").toString();
    }

    /** Ordem dos {@code xf} aqui define as constantes ESTILO_* no topo da classe. */
    private static String stylesXml() {
        return """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                <numFmts count="3">
                <numFmt numFmtId="164" formatCode="&quot;R$&quot;\\ #,##0.00"/>
                <numFmt numFmtId="165" formatCode="dd/mm/yyyy\\ hh:mm"/>
                <numFmt numFmtId="166" formatCode="dd/mm/yyyy"/>
                </numFmts>
                <fonts count="2">
                <font><sz val="11"/><name val="Calibri"/></font>
                <font><b/><sz val="11"/><name val="Calibri"/><color rgb="FFFFFFFF"/></font>
                </fonts>
                <fills count="3">
                <fill><patternFill patternType="none"/></fill>
                <fill><patternFill patternType="gray125"/></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FF1D1D1F"/><bgColor indexed="64"/></patternFill></fill>
                </fills>
                <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
                <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                <cellXfs count="5">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
                <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                <xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                <xf numFmtId="166" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                </cellXfs>
                </styleSheet>""";
    }

    /** 0 → A, 25 → Z, 26 → AA. */
    private static String coluna(int indice) {
        StringBuilder sb = new StringBuilder();
        int n = indice;
        while (n >= 0) {
            sb.insert(0, (char) ('A' + (n % 26)));
            n = n / 26 - 1;
        }
        return sb.toString();
    }

    /**
     * Escapa para XML e remove caracteres de controle. Um único byte inválido
     * vindo de um campo digitado torna o arquivo inteiro ilegível para o Excel.
     */
    private static String escapar(String texto) {
        StringBuilder sb = new StringBuilder(texto.length() + 16);
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&apos;");
                default -> {
                    if (c == '\t' || c == '\n' || c == '\r' || c >= 0x20) {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
