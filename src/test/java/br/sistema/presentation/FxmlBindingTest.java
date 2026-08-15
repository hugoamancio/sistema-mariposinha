package br.sistema.presentation;

import javafx.fxml.FXML;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.ProcessingInstruction;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Confere que cada campo {@code @FXML} dos controladores tem um {@code fx:id}
 * correspondente no FXML, com tipo compatível.
 *
 * <p>Esse desencontro é a falha clássica de tela JavaFX: o carregamento passa,
 * o campo fica {@code null} e a tela só quebra quando alguém clica no lugar
 * errado, em produção. Aqui o erro aparece no build, sem precisar subir a
 * interface gráfica — o que também torna o teste utilizável em ambiente sem
 * display.
 */
class FxmlBindingTest {

    private static final Path DIRETORIO_FXML = Path.of("src", "main", "resources", "fxml");

    @TestFactory
    Stream<DynamicTest> cadaTelaTemSeusCamposLigados() throws IOException {
        assertTrue(Files.isDirectory(DIRETORIO_FXML), "diretório de FXML não encontrado");
        try (Stream<Path> arquivos = Files.list(DIRETORIO_FXML)) {
            return arquivos
                    .filter(p -> p.getFileName().toString().endsWith(".fxml"))
                    .sorted()
                    .toList()
                    .stream()
                    .map(arquivo -> DynamicTest.dynamicTest(
                            arquivo.getFileName().toString(),
                            () -> verificar(arquivo)));
        }
    }

    private void verificar(Path arquivo) throws Exception {
        Document doc = parse(arquivo);
        Element raiz = doc.getDocumentElement();
        String controlador = raiz.getAttribute("fx:controller");
        if (controlador == null || controlador.isBlank()) {
            return; // FXML sem controlador não tem o que ligar
        }

        Class<?> classe = carregar(controlador);
        assertNotNull(classe, "controlador não encontrado: " + controlador);
        Map<String, String> idParaTag = coletarIds(raiz);
        Map<String, String> importes = coletarImports(doc);

        List<String> problemas = new ArrayList<>();
        for (Field campo : classe.getDeclaredFields()) {
            if (!campo.isAnnotationPresent(FXML.class)) {
                continue;
            }
            String tag = idParaTag.get(campo.getName());
            if (tag == null) {
                problemas.add("campo @FXML '" + campo.getName()
                        + "' não tem fx:id correspondente em " + arquivo.getFileName());
                continue;
            }
            Class<?> tipoNoFxml = resolver(tag, importes);
            if (tipoNoFxml != null && !campo.getType().isAssignableFrom(tipoNoFxml)) {
                problemas.add("campo @FXML '" + campo.getName() + "' é " + campo.getType().getSimpleName()
                        + " mas o FXML declara <" + tag + ">");
            }
        }
        if (!problemas.isEmpty()) {
            fail(String.join("\n", problemas));
        }
    }

    private static Document parse(Path arquivo) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(arquivo.toFile());
        assertNotNull(doc.getDocumentElement(), "FXML vazio: " + arquivo);
        return doc;
    }

    /** fx:id → nome da tag onde ele aparece. */
    private static Map<String, String> coletarIds(Element raiz) {
        Map<String, String> ids = new HashMap<>();
        percorrer(raiz, ids);
        return ids;
    }

    private static void percorrer(Element elemento, Map<String, String> ids) {
        String id = elemento.getAttribute("fx:id");
        if (id != null && !id.isBlank()) {
            ids.put(id, elemento.getTagName());
        }
        NodeList filhos = elemento.getChildNodes();
        for (int i = 0; i < filhos.getLength(); i++) {
            Node filho = filhos.item(i);
            if (filho instanceof Element el) {
                percorrer(el, ids);
            }
        }
    }

    /** Nome simples → pacote, a partir das instruções {@code <?import ?>}. */
    private static Map<String, String> coletarImports(Document doc) {
        Map<String, String> importes = new HashMap<>();
        NodeList filhos = doc.getChildNodes();
        for (int i = 0; i < filhos.getLength(); i++) {
            if (!(filhos.item(i) instanceof ProcessingInstruction pi) || !"import".equals(pi.getTarget())) {
                continue;
            }
            String fqn = pi.getData().trim();
            int ponto = fqn.lastIndexOf('.');
            if (ponto > 0 && !fqn.endsWith(".*")) {
                importes.put(fqn.substring(ponto + 1), fqn);
            }
        }
        return importes;
    }

    private static Class<?> resolver(String tag, Map<String, String> importes) {
        String fqn = importes.get(tag);
        if (fqn == null) {
            return null; // tag sem import explícito: sem como conferir o tipo
        }
        return carregar(fqn);
    }

    /**
     * Carrega a classe <b>sem inicializá-la</b>.
     *
     * <p>Inicializar {@code javafx.scene.control.*} exige o toolkit gráfico, que
     * não sobe em build headless. Como aqui só interessa a estrutura (campos e
     * tipos), o carregamento sem inicialização basta.
     */
    private static Class<?> carregar(String fqn) {
        try {
            return Class.forName(fqn, false, FxmlBindingTest.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }
}
