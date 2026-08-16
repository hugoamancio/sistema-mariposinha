package br.sistema.infrastructure.fiscal;

import br.sistema.application.port.fiscal.DadosEmissaoFiscal;
import br.sistema.application.port.fiscal.FiscalEmissorPort;
import br.sistema.application.port.fiscal.ResultadoEmissaoFiscal;
import br.sistema.domain.model.fiscal.Emitente;
import br.sistema.domain.model.fiscal.FiscalRegras;
import br.sistema.domain.model.fiscal.UnidadeFederativa;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Emissor simulado — não fala com a SEFAZ.
 *
 * <p>Continua sem valor fiscal, mas deixou de ser puro ruído: a chave de acesso
 * agora é montada com a estrutura oficial (cUF, AAMM, CNPJ, modelo, série,
 * número, tipo de emissão, código numérico e dígito verificador módulo 11) e o
 * XML reflete os dados que a nota realmente carrega.
 *
 * <p>A mudança é deliberada. Antes a chave era o prefixo "3526" seguido de
 * dígitos aleatórios — um valor que <i>parece</i> uma chave, passa por qualquer
 * inspeção superficial e é rejeitado no primeiro contato com a SEFAZ. Um
 * simulador que erra silenciosamente é pior que nenhum: ele valida um caminho
 * que não existe. Agora, se o emitente estiver mal configurado, a simulação
 * falha aqui — que é onde o erro custa barato.
 */
public final class StubFiscalEmissorAdapter implements FiscalEmissorPort {

    /** Modelo 65 = NFC-e (consumidor final presencial). */
    private static final String MODELO_NFCE = "65";
    /** tpEmis 1 = emissão normal. */
    private static final String TIPO_EMISSAO_NORMAL = "1";

    private static final DateTimeFormatter ANO_MES =
            DateTimeFormatter.ofPattern("yyMM").withZone(ZoneId.systemDefault());

    private volatile boolean forcingFailure;

    public StubFiscalEmissorAdapter() {
    }

    public static StubFiscalEmissorAdapter forcingFailure() {
        StubFiscalEmissorAdapter adapter = new StubFiscalEmissorAdapter();
        adapter.forcingFailure = true;
        return adapter;
    }

    @Override
    public StatusIntegracaoFiscal status() {
        return new StatusIntegracaoFiscal(
                false,
                "Emissão fiscal em modo simulado: nenhuma integração com a SEFAZ foi configurada. "
                        + "As notas listadas servem para conferência interna e não têm valor fiscal.");
    }

    @Override
    public ResultadoEmissaoFiscal emit(DadosEmissaoFiscal dados) {
        if (forcingFailure) {
            return ResultadoEmissaoFiscal.falhaTecnica("Emissão simulada com falha (teste)");
        }
        try {
            String chave = gerarChaveAcesso(dados);
            Path xmlPath = gravarXmlSimulado(dados, chave);
            return ResultadoEmissaoFiscal.autorizada(
                    chave,
                    "SIMULADO-" + dados.numeroNota(),
                    xmlPath.toString(),
                    null,
                    null);
        } catch (IOException e) {
            return ResultadoEmissaoFiscal.falhaTecnica("Falha ao gravar XML simulado: " + e.getMessage());
        }
    }

    /**
     * Monta uma chave de acesso de 44 dígitos com a estrutura oficial.
     *
     * <p>Quando o emitente ainda não está configurado, usa CNPJ zerado e a UF de
     * São Paulo apenas para manter o formato — a nota continua sendo simulada de
     * ponta a ponta.
     */
    private static String gerarChaveAcesso(DadosEmissaoFiscal dados) {
        Emitente emitente = dados.emitente();
        int codigoUf = UnidadeFederativa.porSigla(emitente.endereco().uf())
                .map(UnidadeFederativa::codigoIbge)
                .orElse(UnidadeFederativa.SP.codigoIbge());

        String cnpj = emitente.cnpj().isEmpty()
                ? "0".repeat(14)
                : padLeft(FiscalRegras.apenasDigitos(emitente.cnpj()), 14);

        String serie = padLeft(FiscalRegras.apenasDigitos(dados.serie().orElse("1")), 3);
        String numero = padLeft(FiscalRegras.apenasDigitos(dados.numeroNota()), 9);
        String codigoNumerico = String.format("%08d", ThreadLocalRandom.current().nextInt(100_000_000));

        String semDv = String.format("%02d", codigoUf)
                + ANO_MES.format(dados.dataEmissao())
                + cnpj
                + MODELO_NFCE
                + serie
                + numero
                + TIPO_EMISSAO_NORMAL
                + codigoNumerico;

        return semDv + FiscalRegras.digitoVerificadorChave(semDv);
    }

    private static Path gravarXmlSimulado(DadosEmissaoFiscal dados, String chave) throws IOException {
        Path dir = Path.of(System.getProperty("java.io.tmpdir"), "sistema-nfce");
        Files.createDirectories(dir);
        Path file = dir.resolve(dados.numeroNota() + ".xml");

        StringBuilder itens = new StringBuilder();
        for (DadosEmissaoFiscal.LinhaEmissaoFiscal linha : dados.linhas()) {
            itens.append("""
                        <item codigo="%s" descricao="%s" quantidade="%d" total="%s" ncm="%s" cfop="%s"/>
                    """.formatted(
                    escapar(linha.produtoCodigo()),
                    escapar(linha.descricao()),
                    linha.quantidade(),
                    linha.valorLinha(),
                    linha.dadosFiscais().ncm().orElse(""),
                    linha.dadosFiscais().cfop().orElse("")));
        }

        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!-- DOCUMENTO SIMULADO. Nenhuma comunicação com a SEFAZ ocorreu. -->
                <NFCeSimulada chave="%s" numero="%s" serie="%s" total="%s">
                  <emitente cnpj="%s" razaoSocial="%s"/>
                  <itens>
                %s  </itens>
                </NFCeSimulada>
                """.formatted(
                chave,
                escapar(dados.numeroNota()),
                escapar(dados.serie().orElse("1")),
                dados.totalVenda(),
                dados.emitente().cnpj(),
                escapar(dados.emitente().razaoSocial()),
                itens);

        Files.writeString(file, xml);
        return file;
    }

    private static String padLeft(String valor, int tamanho) {
        if (valor.length() >= tamanho) {
            return valor.substring(valor.length() - tamanho);
        }
        return "0".repeat(tamanho - valor.length()) + valor;
    }

    private static String escapar(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
