package br.sistema.infrastructure.persistence;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * §22.5 — detecta concatenação de variáveis em literais SQL (risco de injeção).
 * JPQL estático em várias linhas ({@code "..." + "..."}) não é considerado violação.
 */
class SqlParameterizationTest {

    private static final Pattern VARIABLE_SQL_CONCAT = Pattern.compile(
            "\"\\s*(SELECT|INSERT|UPDATE|DELETE|FROM|WHERE)\\b[^\"]*\"\\s*\\+\\s*[a-zA-Z_]",
            Pattern.CASE_INSENSITIVE);

    @Test
    void jpaRepositoriesAvoidVariableSqlConcat() throws IOException {
        Path root = Path.of("src/main/java/br/sistema/infrastructure/persistence");
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(p -> p.toString().endsWith("Repository.java"))
                    .forEach(file -> scan(file, violations));
        }
        if (!violations.isEmpty()) {
            fail("Concatenação de variável em literal SQL:\n" + String.join("\n", violations));
        }
    }

    @Test
    void auditoriaRepositoryUsesParameterizedQuery() throws IOException {
        String content = Files.readString(Path.of(
                "src/main/java/br/sistema/infrastructure/persistence/jpa/repository/JpaAuditoriaRepository.java"));
        assertTrue(content.contains("setParameter"),
                "JpaAuditoriaRepository.listar deve usar setParameter");
    }

    private static void scan(Path file, List<String> violations) {
        try {
            String content = Files.readString(file);
            if (VARIABLE_SQL_CONCAT.matcher(content).find()) {
                violations.add(file.toString());
            }
        } catch (IOException e) {
            violations.add(file + " (erro leitura: " + e.getMessage() + ")");
        }
    }
}
