package br.sistema.presentation;

import javafx.css.CssParser;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Garante que todas as folhas de estilo são analisáveis pelo JavaFX.
 *
 * <p>Uma regra malformada não derruba a aplicação: o JavaFX apenas descarta o
 * trecho e segue. O resultado é um controle "sem estilo" no meio da tela, que só
 * se descobre olhando. Este teste transforma esse silêncio em falha de build.
 *
 * <p>Roda sem toolkit gráfico — {@link CssParser} é análise de texto pura.
 */
class StylesheetParseTest {

    private static final List<Path> DIRETORIOS = List.of(
            Path.of("src", "main", "resources", "styles"),
            Path.of("src", "main", "resources", "css"));

    @TestFactory
    Stream<DynamicTest> cadaFolhaDeEstiloEhValida() {
        return DIRETORIOS.stream()
                .flatMap(StylesheetParseTest::listarCss)
                .map(arquivo -> DynamicTest.dynamicTest(
                        arquivo.getFileName().toString(),
                        () -> verificar(arquivo)));
    }

    private static void verificar(Path arquivo) throws Exception {
        CssParser parser = new CssParser();
        CssParser.errorsProperty().clear();

        var folha = parser.parse(arquivo.toUri().toURL());

        assertNotNull(folha, "não foi possível analisar " + arquivo.getFileName());
        List<CssParser.ParseError> erros = List.copyOf(CssParser.errorsProperty());
        if (!erros.isEmpty()) {
            fail(arquivo.getFileName() + " tem erro de CSS:\n"
                    + erros.stream().map(CssParser.ParseError::getMessage).reduce("", (a, b) -> a + "\n" + b));
        }
        assertTrue(folha.getRules().size() > 0, arquivo.getFileName() + " não produziu nenhuma regra");
    }

    private static Stream<Path> listarCss(Path diretorio) {
        if (!Files.isDirectory(diretorio)) {
            return Stream.empty();
        }
        try (Stream<Path> arquivos = Files.list(diretorio)) {
            return arquivos
                    .filter(p -> p.getFileName().toString().endsWith(".css"))
                    .sorted()
                    .toList()
                    .stream();
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao listar " + diretorio, e);
        }
    }
}
