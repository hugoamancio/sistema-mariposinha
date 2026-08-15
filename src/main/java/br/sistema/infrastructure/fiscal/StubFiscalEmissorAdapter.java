package br.sistema.infrastructure.fiscal;

import br.sistema.application.port.fiscal.DadosEmissaoFiscal;
import br.sistema.application.port.fiscal.FiscalEmissorPort;
import br.sistema.application.port.fiscal.ResultadoEmissaoFiscal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

public final class StubFiscalEmissorAdapter implements FiscalEmissorPort {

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
            return new ResultadoEmissaoFiscal(
                    false,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.of("Emissão simulada com falha (teste)"));
        }
        try {
            String chave = gerarChaveAcesso(dados.numeroNota());
            Path xmlPath = gravarXmlPlaceholder(dados.numeroNota());
            return new ResultadoEmissaoFiscal(
                    true,
                    Optional.of(chave),
                    Optional.of(xmlPath.toString()),
                    Optional.empty());
        } catch (IOException e) {
            return new ResultadoEmissaoFiscal(
                    false,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.of("Falha ao gravar XML simulado: " + e.getMessage()));
        }
    }

    private static String gerarChaveAcesso(String numeroNota) {
        String base = "3526" + numeroNota.replaceAll("\\D", "");
        StringBuilder sb = new StringBuilder(base);
        while (sb.length() < 44) {
            sb.append(ThreadLocalRandom.current().nextInt(10));
        }
        return sb.substring(0, 44);
    }

    private static Path gravarXmlPlaceholder(String numeroNota) throws IOException {
        Path dir = Path.of(System.getProperty("java.io.tmpdir"), "sistema-nfce");
        Files.createDirectories(dir);
        Path file = dir.resolve(numeroNota + ".xml");
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <NFCeStub numero="%s"/>
                """.formatted(numeroNota);
        Files.writeString(file, xml);
        return file;
    }
}
