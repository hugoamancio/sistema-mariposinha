package br.sistema.presentation.venda;

import br.sistema.application.dto.ResumoVendaConcluida;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Venda;
import br.sistema.reports.ReciboPdfGenerator;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import br.sistema.presentation.shell.Refreshable;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Controlador do PDV (ponto de venda).
 *
 * <p><b>Campo unificado.</b> Existe uma única entrada de produto na tela. Ela
 * atende, pelo mesmo caminho:
 *
 * <ul>
 *   <li>código da etiqueta;</li>
 *   <li>código de barras;</li>
 *   <li>código interno / SKU;</li>
 *   <li>nome ou descrição (busca textual com sugestões);</li>
 *   <li>leitura por scanner.</li>
 * </ul>
 *
 * <p><b>ENTER / Adicionar.</b> Resolve o texto como código
 * ({@link br.sistema.application.service.VendaService#adicionarPorCodigo}),
 * adiciona ao carrinho, limpa o campo e devolve o foco. Se o código não existir,
 * o texto é devolvido ao campo e sugestões textuais são exibidas.
 *
 * <p><b>Scanner.</b> O leitor funciona como teclado e termina com ENTER, ou seja,
 * cai exatamente no mesmo tratador. Cada leitura é enfileirada e processada em
 * série, de modo que bips rápidos e consecutivos (BIP BIP BIP) não geram
 * condição de corrida nem perda de itens. Nenhum clique é necessário.
 *
 * <p><b>F4.</b> Não abre busca separada: apenas devolve o foco a este campo.
 */
public class PdvController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(PdvController.class);
    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
    /** Espera antes de disparar a busca textual, para não consultar a cada tecla. */
    private static final Duration DEBOUNCE_BUSCA = Duration.millis(260);
    private static final int MAX_SUGESTOES = 8;
    /** Janela em que um ENTER sem texto é tratado como sufixo do leitor. */
    private static final long JANELA_SUFIXO_MS = 500;

    @FXML private BorderPane pdvRoot;
    @FXML private ToggleButton btnModoLeitor;
    @FXML private ToggleButton btnModoDigitar;
    @FXML private AppTextField scanField;
    @FXML private AppButton btnAdicionar;
    @FXML private ListView<PdvBuscaRow> sugestoesList;
    @FXML private Label scanStatus;
    @FXML private Label itensCountLabel;
    @FXML private AppTableView<PdvCartRow> tabelaCarrinho;
    @FXML private Label lblSubtotal;
    @FXML private Label lblDesconto;
    @FXML private Label lblTotal;
    @FXML private AppTextField descontoField;
    @FXML private AppButton btnAplicarDesconto;
    @FXML private AppButton btnMenos;
    @FXML private AppButton btnMais;
    @FXML private AppButton btnRemoverItem;
    @FXML private AppButton btnCancelarVenda;
    @FXML private AppButton btnFinalizar;

    private final javafx.collections.ObservableList<PdvCartRow> cartRows =
            javafx.collections.FXCollections.observableArrayList();

    private final javafx.collections.ObservableList<PdvBuscaRow> sugestoes =
            javafx.collections.FXCollections.observableArrayList();

    /** Adições aguardando processamento (bips em sequência, ENTER, sugestões). */
    private final Deque<PedidoAdicao> scanQueue = new ArrayDeque<>();
    private boolean scanRunning;
    private boolean busy;
    /** true = modo LEITOR (captura global + adiciona automático); false = DIGITAR (só no ENTER/Adicionar). */
    private boolean modoLeitor = true;
    private BigDecimal ultimoTotal = BigDecimal.ZERO;
    private Map<Long, Integer> qtyByProduto = new HashMap<>();
    private PauseTransition statusReset;
    private PauseTransition buscaDebounce;
    /** Descarta respostas de buscas obsoletas quando a digitação é rápida. */
    private long buscaSeq;
    /** Evita que a limpeza programática do campo dispare uma busca textual. */
    private boolean suprimirBusca;
    /** Detecta se o que está entrando no campo veio do leitor ou do teclado. */
    private final ScannerRitmo ritmo = new ScannerRitmo();
    /** Envia o código sozinho quando o leitor não manda ENTER no fim. */
    private PauseTransition envioAutomatico;
    /** Momento do último envio, para absorver o ENTER que chega depois dele. */
    private long ultimoEnvioMs;

    @FXML
    void initialize() {
        configureTable();
        tabelaCarrinho.setItems(cartRows);
        configurarCampoUnificado();

        btnAplicarDesconto.setOnAction(e -> aplicarDesconto());
        btnMais.setOnAction(e -> alterarQuantidadeSelecionada(1));
        btnMenos.setOnAction(e -> alterarQuantidadeSelecionada(-1));
        btnRemoverItem.setOnAction(e -> removerItem());
        btnCancelarVenda.setOnAction(e -> cancelarVenda());
        btnFinalizar.setOnAction(e -> onFinalizar());
        btnFinalizar.setDisable(true);

        cartRows.addListener((javafx.collections.ListChangeListener.Change<? extends PdvCartRow> c) -> {
            btnFinalizar.setDisable(cartRows.isEmpty());
            atualizarContagem();
        });
        tabelaCarrinho.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                alterarQuantidadeSelecionada(1);
            }
        });

        statusReset = new PauseTransition(Duration.seconds(2.6));
        statusReset.setOnFinished(e -> mostrarPronto());

        configurarModos();
        installShortcuts();
        instalarCapturaDoLeitor();
        refresh();
        Platform.runLater(scanField::requestFocus);
    }

    /**
     * Configura o alternador Leitor/Digitar.
     *
     * <ul>
     *   <li><b>Leitor</b>: captura o teclado do scanner em toda a tela, acumula o
     *       código e adiciona automaticamente ao fim da leitura (ENTER ou pausa).
     *       O botão "Adicionar" fica oculto.</li>
     *   <li><b>Digitar</b>: o operador digita e só adiciona ao clicar em
     *       "Adicionar" ou pressionar ENTER — nunca caractere a caractere. A
     *       captura global fica desligada.</li>
     * </ul>
     */
    private void configurarModos() {
        ToggleGroup grupo = new ToggleGroup();
        btnModoLeitor.setToggleGroup(grupo);
        btnModoDigitar.setToggleGroup(grupo);
        btnModoLeitor.setSelected(modoLeitor);
        btnModoDigitar.setSelected(!modoLeitor);
        // Impede desmarcar os dois (sempre um modo ativo).
        grupo.selectedToggleProperty().addListener((obs, antigo, novo) -> {
            if (novo == null && antigo != null) {
                antigo.setSelected(true);
                return;
            }
            modoLeitor = btnModoLeitor.isSelected();
            aplicarModo();
        });
        aplicarModo();
    }

    /** Aplica a visibilidade/estado conforme o modo atual. */
    private void aplicarModo() {
        // Botão "Adicionar" só faz sentido no modo Digitar.
        btnAdicionar.setVisible(!modoLeitor);
        btnAdicionar.setManaged(!modoLeitor);
        if (modoLeitor) {
            esconderSugestoes();
            scanField.setPromptText("Escaneie a etiqueta ou o código de barras…");
        } else {
            scanField.setPromptText("Digite o código e clique em Adicionar (ou ENTER)");
        }
        mostrarPronto();
        focarScan();
    }

    // ----------------------------------------------------------------------
    // Captura do leitor em toda a tela de vendas
    // ----------------------------------------------------------------------

    /**
     * Faz o bip funcionar em qualquer lugar do PDV, com ou sem o campo focado.
     *
     * <p>O leitor se comporta como teclado: se o foco estiver num botão, na
     * tabela ou em lugar nenhum, os caracteres do código se perdem e o operador
     * precisa clicar no campo antes de bipar. O filtro fica na <b>cena</b> — e não
     * em {@code pdvRoot} — porque eventos de teclado só sobem pela árvore a partir
     * de quem tem o foco; com o foco fora do PDV (um botão da barra lateral, por
     * exemplo) um filtro em {@code pdvRoot} nunca seria chamado.
     *
     * <p>O filtro é ligado e desligado junto com a cena, de modo que a captura só
     * existe enquanto a tela de vendas está montada — trocar de tela não deixa um
     * ouvinte solto roubando teclas de outras telas.
     */
    private void instalarCapturaDoLeitor() {
        // Duração inicial só de partida; cada caractere a recalcula pelo ritmo real.
        envioAutomatico = new PauseTransition(Duration.millis(ScannerRitmo.ESPERA_MAX_MS));
        envioAutomatico.setOnFinished(e -> enviarSeForLeitura());

        EventHandler<KeyEvent> digitacao = this::capturarCaractere;
        EventHandler<KeyEvent> enter = this::capturarEnter;
        pdvRoot.sceneProperty().addListener((obs, anterior, nova) -> {
            if (anterior != null) {
                anterior.removeEventFilter(KeyEvent.KEY_TYPED, digitacao);
                anterior.removeEventFilter(KeyEvent.KEY_PRESSED, enter);
            }
            if (nova != null) {
                nova.addEventFilter(KeyEvent.KEY_TYPED, digitacao);
                nova.addEventFilter(KeyEvent.KEY_PRESSED, enter);
            }
        });
        if (pdvRoot.getScene() != null) {
            pdvRoot.getScene().addEventFilter(KeyEvent.KEY_TYPED, digitacao);
            pdvRoot.getScene().addEventFilter(KeyEvent.KEY_PRESSED, enter);
        }
    }

    /** Cada caractere digitado ou bipado enquanto o PDV está ativo. */
    private void capturarCaractere(KeyEvent event) {
        if (!pdvRecebendoLeitura()) {
            return;
        }
        String texto = event.getCharacter();
        if (texto == null || texto.isEmpty()) {
            return;
        }
        char caractere = texto.charAt(0);
        if (caractere < ' ' || caractere == 127) {
            return; // ENTER, TAB, backspace e afins têm tratamento próprio
        }
        boolean noCampo = scanField.isFocused();
        if (!noCampo && focoEmOutroCampo()) {
            return; // operador escolheu digitar em outro campo (desconto): respeita
        }

        ritmo.registrar(System.currentTimeMillis());
        reagendarEnvioAutomatico();
        if (!noCampo) {
            // Redireciona a leitura para o campo unificado. Só o primeiro
            // caractere precisa ser reinserido à mão; a partir daí o foco já está
            // no campo e o resto do código entra sozinho.
            scanField.requestFocus();
            scanField.appendText(texto);
            scanField.positionCaret(scanField.getText().length());
            event.consume();
        }
    }

    /**
     * Reinicia a espera de fim de leitura, com duração derivada do ritmo medido.
     *
     * <p>Reagendar a cada caractere é o que impede o envio de um código parcial:
     * enquanto o leitor estiver emitindo, o prazo nunca vence. Ele só vence depois
     * que os caracteres realmente pararam de chegar.
     */
    private void reagendarEnvioAutomatico() {
        envioAutomatico.stop();
        envioAutomatico.setDuration(Duration.millis(ritmo.esperaSugeridaMs()));
        envioAutomatico.playFromStart();
    }

    /** ENTER fora do campo (o sufixo do leitor) ainda envia o que já foi lido. */
    private void capturarEnter(KeyEvent event) {
        if (event.getCode() != KeyCode.ENTER || !pdvRecebendoLeitura()) {
            return;
        }
        if (scanField.isFocused() || focoEmOutroCampo() || sugestoesList.isFocused()) {
            return; // o tratador do próprio campo/lista cuida
        }
        if (scanField.getText() != null && !scanField.getText().isBlank()) {
            submeter();
            event.consume();
        }
    }

    /**
     * Envio sem ENTER: só para o que comprovadamente veio de um leitor.
     *
     * <p>Exige as duas condições — ritmo de máquina <i>e</i> código de tamanho
     * plausível — antes de adicionar sozinho. Digitação manual nunca satisfaz a
     * primeira, então continua dependendo do ENTER, como o operador espera.
     */
    private void enviarSeForLeitura() {
        if (!pdvRecebendoLeitura()) {
            return;
        }
        String texto = scanField.getText();
        if (texto == null || texto.isBlank()) {
            return;
        }
        if (ritmo.pareceLeitura(texto.trim().length())) {
            submeter();
        }
    }

    /**
     * O PDV só absorve leituras quando está montado e sem modal por cima —
     * durante pagamento, pergunta de impressão ou venda concluída um bip não pode
     * continuar somando itens ao carrinho por trás da janela.
     */
    private boolean pdvRecebendoLeitura() {
        if (!modoLeitor) {
            return false; // no modo Digitar não há captura global do leitor
        }
        var scene = pdvRoot.getScene();
        if (scene == null) {
            return false; // tela trocada: o filtro nem deveria mais existir
        }
        // Overlays entram sempre como filhos diretos do StackPane raiz
        // (ver PdvOverlay e AppModal), então basta olhar esse nível.
        if (scene.getRoot() instanceof StackPane host) {
            for (javafx.scene.Node filho : host.getChildren()) {
                if (filho.getStyleClass().contains("app-modal-overlay")) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean focoEmOutroCampo() {
        var scene = pdvRoot.getScene();
        if (scene == null) {
            return false;
        }
        var foco = scene.getFocusOwner();
        return foco instanceof javafx.scene.control.TextInputControl && foco != scanField;
    }

    /**
     * Liga o campo unificado: ENTER, botão Adicionar, busca textual com debounce
     * e navegação por teclado até a lista de sugestões.
     */
    private void configurarCampoUnificado() {
        sugestoesList.setItems(sugestoes);
        sugestoesList.setFocusTraversable(false);
        sugestoesList.setCellFactory(v -> new ListCell<PdvBuscaRow>() {
            @Override
            protected void updateItem(PdvBuscaRow row, boolean empty) {
                super.updateItem(row, empty);
                if (empty || row == null) {
                    setText(null);
                    getStyleClass().remove("pdv-busca-nao-vendavel");
                    return;
                }
                setText(row.nome() + "   ·   " + row.codigo() + "   ·   " + row.precoFmt()
                        + (row.vendavel() ? "   ·   " + row.quantidade() + " em estoque" : "   ·   indisponível"));
                if (!row.vendavel() && !getStyleClass().contains("pdv-busca-nao-vendavel")) {
                    getStyleClass().add("pdv-busca-nao-vendavel");
                } else if (row.vendavel()) {
                    getStyleClass().remove("pdv-busca-nao-vendavel");
                }
            }
        });
        esconderSugestoes();

        buscaDebounce = new PauseTransition(DEBOUNCE_BUSCA);
        buscaDebounce.setOnFinished(e -> resolverOuSugerir());

        scanField.textProperty().addListener((obs, antigo, novo) -> {
            if (suprimirBusca) {
                return;
            }
            if (novo == null || novo.isBlank()) {
                buscaDebounce.stop();
                esconderSugestoes();
                return;
            }
            buscaDebounce.playFromStart();
        });

        // ENTER — do operador ou do scanner, que envia "código + ENTER".
        scanField.setOnAction(e -> submeter());
        btnAdicionar.setOnAction(e -> submeter());

        // Seta para baixo desce para as sugestões sem perder o fluxo de teclado.
        scanField.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.DOWN && !sugestoes.isEmpty()) {
                sugestoesList.requestFocus();
                sugestoesList.getSelectionModel().selectFirst();
                event.consume();
            }
        });
        sugestoesList.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                adicionarSugestaoSelecionada();
                event.consume();
            } else if (event.getCode() == KeyCode.ESCAPE) {
                esconderSugestoes();
                focarScan();
                event.consume();
            }
        });
        sugestoesList.setOnMouseClicked(e -> adicionarSugestaoSelecionada());
    }

    /** Atalhos de teclado do PDV, escopados a esta tela. */
    private void installShortcuts() {
        pdvRoot.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            switch (event.getCode()) {
                // F2 e F4 fazem a mesma coisa: focar o campo unificado. F4 não
                // abre mais uma busca separada — só existe um caminho de entrada.
                case F2, F4 -> { focarScan(); event.consume(); }
                case F8 -> { onFinalizar(); event.consume(); }
                case ESCAPE -> {
                    if (scanField.getText() != null && !scanField.getText().isEmpty()) {
                        limparCampo();
                        event.consume();
                    } else if (sugestoesList.isVisible()) {
                        esconderSugestoes();
                        event.consume();
                    }
                }
                default -> { /* demais teclas seguem para os campos */ }
            }
        });
    }

    @Override
    public void refresh() {
        runServiceTask(
                () -> UiContext.get().vendaService().obterOuIniciarVendaAberta(),
                venda -> {
                    applyVenda(venda, null);
                    mostrarPronto();
                },
                msg -> mostrarErro("Erro ao carregar venda"));
    }

    // ----------------------------------------------------------------------
    // Campo unificado: ENTER/Adicionar, scanner e sugestões textuais
    // ----------------------------------------------------------------------

    /**
     * Único ponto de entrada de produto: acionado por ENTER (operador ou scanner)
     * e pelo botão Adicionar. Sempre trata o texto como código primeiro — a busca
     * textual é o caminho de fallback, exibido como sugestões.
     */
    private void submeter() {
        buscaDebounce.stop();
        if (envioAutomatico != null) {
            envioAutomatico.stop();
        }
        String texto = scanField.getText();
        if (texto == null || texto.isBlank()) {
            // Campo vazio logo após um envio é o ENTER de sufixo do leitor
            // chegando atrasado, não engano do operador — não vira erro na tela.
            if (System.currentTimeMillis() - ultimoEnvioMs > JANELA_SUFIXO_MS) {
                mostrarErro("Digite ou escaneie um código");
            }
            focarScan();
            return;
        }
        ultimoEnvioMs = System.currentTimeMillis();
        String codigo = texto.trim();
        // Limpa antes de enfileirar: prepara o campo para o próximo bip e evita
        // que um ENTER repetido do leitor reprocesse o mesmo código.
        limparCampo();
        enfileirarAdicao(new PedidoAdicao(
                "Consultando " + codigo + "…",
                () -> UiContext.get().vendaService().adicionarPorCodigo(codigo),
                codigo));
        focarScan();
    }

    /**
     * Ponto único de adição ao carrinho.
     *
     * <p>Bip do leitor, código digitado com ENTER e clique numa sugestão terminam
     * todos aqui. A fila serializa as adições: cinco bips seguidos viram cinco
     * adições na ordem, sem corrida entre elas e sem nenhuma ser descartada por
     * outra estar em andamento — que era o que acontecia quando a sugestão usava
     * um caminho próprio, protegido por um sinalizador de ocupado.
     */
    private void enfileirarAdicao(PedidoAdicao pedido) {
        scanQueue.addLast(pedido);
        if (!scanRunning) {
            processNextScan();
        }
    }

    /**
     * Uma adição pendente.
     *
     * @param termoParaSugerir texto a devolver ao campo, com sugestões, se a ação
     *                         falhar; {@code null} quando o produto foi escolhido
     *                         numa lista e não há termo a reoferecer.
     */
    private record PedidoAdicao(String statusEmAndamento, ServiceCall<Venda> acao, String termoParaSugerir) {
    }

    private void processNextScan() {
        PedidoAdicao pedido = scanQueue.pollFirst();
        if (pedido == null) {
            scanRunning = false;
            return;
        }
        scanRunning = true;
        mostrarProcessando(pedido.statusEmAndamento());

        // Fotografia das quantidades antes da adição, para saber depois qual linha
        // mudou e destacá-la — vale para bip, digitação e sugestão.
        Map<Long, Integer> antes = new HashMap<>(qtyByProduto);
        Task<Venda> task = new Task<>() {
            @Override
            protected Venda call() throws Exception {
                return pedido.acao().call();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            applyVenda(task.getValue(), null);
            PdvCartRow row = selecionarProdutoAlterado(antes);
            PdvAudioFeedback.playOk();
            esconderSugestoes();
            mostrarOk(row != null
                    ? "✓ Produto adicionado — " + row.nome() + "  (x" + row.quantidade() + ")"
                    : "✓ Produto adicionado");
            focarScan();
            processNextScan();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable cause = task.getException();
            String msg = cause != null && cause.getMessage() != null ? cause.getMessage() : "Produto não encontrado";
            PdvAudioFeedback.playError();
            mostrarErro(msg);
            if (pedido.termoParaSugerir() != null) {
                // O código não casou com etiqueta, código de barras nem SKU. Devolve
                // o texto ao operador (se ele já não digitou outra coisa) e oferece a
                // busca textual como saída — sem modal bloqueante.
                restaurarTermoEsugerir(pedido.termoParaSugerir());
            } else {
                focarScan();
            }
            processNextScan();
        }));
        Thread.startVirtualThread(task);
    }

    private void restaurarTermoEsugerir(String termo) {
        if (scanField.getText() == null || scanField.getText().isEmpty()) {
            suprimirBusca = true;
            scanField.setText(termo);
            suprimirBusca = false;
            scanField.selectAll();
        }
        buscarSugestoes();
        focarScan();
    }

    /**
     * Quando o texto do campo "assenta" (fim do debounce), decide o que fazer:
     *
     * <p><b>Se for um código exato</b> (etiqueta, código de barras ou SKU),
     * adiciona o produto <b>automaticamente</b> ao carrinho — sem exigir ENTER nem
     * clique. É isto que faz um leitor de celular (ex.: "Code to PC"), que às vezes
     * não envia ENTER e digita mais devagar que um leitor USB, funcionar apenas
     * estando na aba de Vendas.
     *
     * <p><b>Caso contrário</b> (texto com espaços ou que não casa com nenhum
     * código), cai na busca textual, exibida como sugestões.
     */
    private void resolverOuSugerir() {
        // No modo Digitar NUNCA adicionamos automaticamente enquanto o operador
        // digita — apenas oferecemos sugestões. A inclusão só ocorre no ENTER ou
        // no botão Adicionar (ver submeter()).
        if (!modoLeitor) {
            buscarSugestoes();
            return;
        }
        String texto = scanField.getText();
        if (texto == null || texto.isBlank()) {
            esconderSugestoes();
            return;
        }
        final String codigo = texto.trim();
        // Texto com espaços é uma busca por nome/descrição, não um código.
        if (codigo.chars().anyMatch(Character::isWhitespace)) {
            buscarSugestoes();
            return;
        }
        Task<Boolean> task = new Task<>() {
            @Override
            protected Boolean call() {
                return UiContext.get().vendaService().localizarPorCodigo(codigo).isPresent();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            // Só age se o operador não mudou o texto enquanto consultávamos
            // (ex.: começou a bipar outro código).
            String atual = scanField.getText() == null ? "" : scanField.getText().trim();
            if (!atual.equals(codigo)) {
                return;
            }
            if (Boolean.TRUE.equals(task.getValue())) {
                limparCampo();
                esconderSugestoes();
                ultimoEnvioMs = System.currentTimeMillis();
                enfileirarAdicao(new PedidoAdicao(
                        "Consultando " + codigo + "…",
                        () -> UiContext.get().vendaService().adicionarPorCodigo(codigo),
                        codigo));
                focarScan();
            } else {
                buscarSugestoes();
            }
        }));
        task.setOnFailed(e -> Platform.runLater(this::buscarSugestoes));
        Thread.startVirtualThread(task);
    }

    /** Busca textual (nome/descrição/código) exibida como sugestões abaixo do campo. */
    private void buscarSugestoes() {
        String termo = scanField.getText();
        if (termo == null || termo.isBlank()) {
            esconderSugestoes();
            return;
        }
        final String consulta = termo.trim();
        final long seq = ++buscaSeq;
        Task<List<PdvBuscaRow>> task = new Task<>() {
            @Override
            protected List<PdvBuscaRow> call() {
                return UiContext.get().produtoService().listar(consulta).stream()
                        .map(PdvBuscaRow::from)
                        .limit(MAX_SUGESTOES)
                        .toList();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            if (seq != buscaSeq) {
                return; // resposta obsoleta: já há uma busca mais recente
            }
            List<PdvBuscaRow> encontrados = task.getValue();
            if (encontrados.isEmpty()) {
                esconderSugestoes();
                return;
            }
            sugestoes.setAll(encontrados);
            mostrarSugestoes();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            if (seq == buscaSeq) {
                esconderSugestoes();
                mostrarErro("Não foi possível buscar produtos. Tente novamente.");
            }
        }));
        Thread.startVirtualThread(task);
    }

    private void adicionarSugestaoSelecionada() {
        PdvBuscaRow selecionada = sugestoesList.getSelectionModel().getSelectedItem();
        if (selecionada == null) {
            return;
        }
        if (!selecionada.vendavel()) {
            PdvAudioFeedback.playError();
            mostrarErro("Produto indisponível para venda: " + selecionada.nome());
            return;
        }
        limparCampo();
        esconderSugestoes();
        // Mesma fila do bip e do ENTER: um único caminho de adição.
        enfileirarAdicao(new PedidoAdicao(
                "Adicionando " + selecionada.nome() + "…",
                () -> UiContext.get().vendaService().adicionarPorProdutoId(selecionada.id(), 1),
                null));
        focarScan();
    }

    private void mostrarSugestoes() {
        sugestoesList.setVisible(true);
        sugestoesList.setManaged(true);
    }

    private void esconderSugestoes() {
        sugestoes.clear();
        sugestoesList.getSelectionModel().clearSelection();
        sugestoesList.setVisible(false);
        sugestoesList.setManaged(false);
    }

    /** Limpa o campo sem disparar a busca textual do listener. */
    private void limparCampo() {
        suprimirBusca = true;
        scanField.clear();
        suprimirBusca = false;
        if (buscaDebounce != null) {
            buscaDebounce.stop();
        }
        if (envioAutomatico != null) {
            envioAutomatico.stop();
        }
        ritmo.limpar();
    }

    /** Seleciona/rola até a linha do produto cuja quantidade mudou nesta leitura. */
    private PdvCartRow selecionarProdutoAlterado(Map<Long, Integer> antes) {
        Long alterado = null;
        for (PdvCartRow row : cartRows) {
            int anterior = antes.getOrDefault(row.produtoId(), 0);
            if (row.quantidade() > anterior) {
                alterado = row.produtoId();
                break;
            }
        }
        if (alterado == null) {
            return null;
        }
        for (int i = 0; i < cartRows.size(); i++) {
            if (cartRows.get(i).produtoId() == alterado) {
                tabelaCarrinho.getSelectionModel().select(i);
                tabelaCarrinho.scrollTo(Math.max(0, i - 1));
                return cartRows.get(i);
            }
        }
        return null;
    }

    // ----------------------------------------------------------------------
    // Ações do carrinho
    // ----------------------------------------------------------------------

    private void removerItem() {
        PdvCartRow selected = tabelaCarrinho.getSelectionModel().getSelectedItem();
        if (selected == null) {
            mostrarErro("Selecione um item para remover");
            return;
        }
        runServiceTask(
                () -> UiContext.get().vendaService().removerItem(selected.itemId()),
                venda -> { applyVenda(venda, null); mostrarPronto(); focarScan(); },
                msg -> { PdvAudioFeedback.playError(); mostrarErro(msg); }
        );
    }

    private void alterarQuantidadeSelecionada(int delta) {
        PdvCartRow selected = tabelaCarrinho.getSelectionModel().getSelectedItem();
        if (selected == null) {
            mostrarErro("Selecione um item");
            return;
        }
        int nova = selected.quantidade() + delta;
        if (nova <= 0) {
            removerItem();
            return;
        }
        runServiceTask(
                () -> UiContext.get().vendaService().alterarQuantidadeItem(selected.itemId(), nova),
                venda -> {
                    applyVenda(venda, selected.produtoId());
                    focarScan();
                },
                msg -> { PdvAudioFeedback.playError(); mostrarErro(msg); }
        );
    }

    private void aplicarDesconto() {
        try {
            BigDecimal desconto = parseDecimal(descontoField.getText());
            runServiceTask(
                    () -> UiContext.get().vendaService().aplicarDescontoVenda(desconto),
                    venda -> { applyVenda(venda, null); mostrarPronto(); },
                    msg -> { PdvAudioFeedback.playError(); mostrarErro(msg); }
            );
        } catch (IllegalArgumentException e) {
            mostrarErro(e.getMessage());
            PdvAudioFeedback.playError();
        }
    }

    /**
     * Passo 1 do fluxo — <b>FINALIZAR VENDA</b>.
     *
     * <p>Abre o pagamento. O diálogo salva a venda uma única vez e devolve a venda
     * concluída; a partir daí nada mais registra venda. Nenhuma impressão parte
     * daqui: confirmar pagamento apenas conclui.
     */
    private void onFinalizar() {
        if (busy || cartRows.isEmpty()) {
            return;
        }
        if (tabelaCarrinho.getScene() == null) {
            return;
        }
        BigDecimal total = ultimoTotal.signum() > 0 ? ultimoTotal : BigDecimal.ZERO;
        // Congela os itens vendidos antes de qualquer refresh: são eles que a tela
        // de conclusão mostra em "Ver detalhes".
        List<PdvCartRow> itensVendidos = List.copyOf(cartRows);
        PagamentoDialogController.show(tabelaCarrinho.getScene().getWindow(), total, resultado -> {
            if (!resultado.sucesso() || resultado.venda() == null) {
                focarScan();
                return;
            }
            PdvAudioFeedback.playOk();
            // O diálogo de pagamento já se removeu da tela antes de chegar aqui.
            perguntarImpressaoRecibo(resultado.venda(), resultado.mensagem(), itensVendidos);
        });
    }

    /**
     * Passo 2 — pergunta, sem imprimir nada ainda.
     *
     * <p>Separado de propósito de {@code FINALIZAR VENDA}: a resposta aqui decide
     * apenas se o recibo vai para a impressora. Qualquer que seja a escolha, a
     * venda já está salva e não é tocada de novo.
     */
    private void perguntarImpressaoRecibo(Venda venda, String mensagemVenda, List<PdvCartRow> itens) {
        if (pdvRoot.getScene() == null) {
            // Tela trocada enquanto o pagamento era processado. A venda está salva;
            // sem cena não há onde mostrar o resumo, então apenas seguimos limpos.
            prepararNovaVenda(mensagemVenda);
            return;
        }
        StackPane host = PdvOverlay.host(pdvRoot.getScene());
        // Sem o passo "Deseja imprimir o recibo?": vai direto para a tela de
        // Venda concluída, que já oferece o botão de imprimir recibo (imprimirAgora=false).
        mostrarVendaConcluida(venda, mensagemVenda, itens, false, host);
    }

    /** Passo 3 — resumo da venda concluída; a impressão, se pedida, roda a partir dele. */
    private void mostrarVendaConcluida(
            Venda venda,
            String mensagemVenda,
            List<PdvCartRow> itens,
            boolean imprimir,
            StackPane host
    ) {
        VendaConcluidaController.show(
                host,
                ResumoVendaConcluida.de(venda),
                mensagemVenda,
                itens,
                imprimir,
                () -> imprimirRecibo(venda),
                () -> prepararNovaVenda(mensagemVenda));
    }

    /**
     * <b>IMPRIMIR RECIBO</b> — passo isolado, sobre a venda que já está no banco.
     *
     * <p>Recebe a {@link Venda} concluída e só formata: nenhuma chamada a
     * {@code concluirVenda}, nenhuma baixa de estoque, nenhum pagamento. Falhar
     * aqui (impressora offline, disco cheio) não desfaz nem duplica a venda —
     * apenas propaga o erro para a tela de conclusão oferecer nova tentativa.
     */
    private void imprimirRecibo(Venda venda) {
        try {
            Path dir = Path.of(System.getProperty("user.home"), "Documents", "Sistema", "recibos");
            Files.createDirectories(dir);
            Path arquivo = dir.resolve("recibo-venda-" + venda.numero() + ".pdf");
            ReciboPdfGenerator.gerar(venda, this::nomeProduto, arquivo);
            abrirArquivo(arquivo);
        } catch (IOException ex) {
            throw new IllegalStateException("Falha ao gravar o recibo: " + ex.getMessage(), ex);
        }
        // Nota fiscal: emitida junto com a venda, mas impressa só agora, por escolha
        // do operador. Ausência de nota emitida não é erro de impressão do recibo.
        try {
            if (venda.id() != null) {
                UiContext.get().notaFiscalService().imprimirNotaDaVenda(venda.id());
            }
        } catch (RuntimeException ex) {
            log.warn("Recibo impresso, mas a nota fiscal da venda {} não pôde ser impressa",
                    venda.numero(), ex);
        }
    }

    /**
     * Passo 4 — deixa o PDV pronto para a próxima venda: carrinho vazio, totais
     * zerados, desconto e pagamento anteriores descartados, foco no campo
     * unificado. {@code refresh()} abre uma venda nova (a anterior está concluída).
     */
    private void prepararNovaVenda(String mensagemVenda) {
        // Limpeza imediata, para a tela não piscar os dados da venda anterior
        // enquanto a nova venda é aberta no banco.
        descontoField.clear();
        cartRows.clear();
        qtyByProduto = new HashMap<>();
        ultimoTotal = BigDecimal.ZERO;
        lblSubtotal.setText(BRL.format(BigDecimal.ZERO));
        lblDesconto.setText(BRL.format(BigDecimal.ZERO));
        lblTotal.setText(BRL.format(BigDecimal.ZERO));
        tabelaCarrinho.getSelectionModel().clearSelection();
        esconderSugestoes();
        limparCampo();
        btnFinalizar.setDisable(true);

        String confirmacao = mensagemVenda != null ? mensagemVenda : "✓ Venda concluída";
        // Abre a próxima venda e só então exibe a confirmação — chamar refresh()
        // aqui sobrescreveria a mensagem com "Leitor pronto".
        runServiceTask(
                () -> UiContext.get().vendaService().obterOuIniciarVendaAberta(),
                venda -> {
                    applyVenda(venda, null);
                    mostrarOk(confirmacao);
                    focarScan();
                },
                msg -> mostrarErro("Venda concluída, mas houve erro ao abrir a próxima: " + msg));
    }

    private String nomeProduto(long produtoId) {
        try {
            return UiContext.get().produtoService().buscarPorId(produtoId).nome();
        } catch (RuntimeException e) {
            return "Produto " + produtoId;
        }
    }

    private void abrirArquivo(Path arquivo) {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            try {
                Desktop.getDesktop().open(arquivo.toFile());
            } catch (IOException e) {
                throw new IllegalStateException("Não foi possível abrir o PDF: " + e.getMessage(), e);
            }
        }
    }

    private void cancelarVenda() {
        if (cartRows.isEmpty()) {
            mostrarErro("Não há venda para cancelar");
            return;
        }
        boolean confirmado = br.sistema.presentation.component.AppDialogs.confirmar(
                "Cancelar venda",
                "Cancelar a venda atual?",
                "Todos os itens do carrinho serão removidos. Esta ação não pode ser desfeita.",
                "Sim, cancelar",
                "Não, voltar");
        if (!confirmado) {
            focarScan();
            return;
        }
        runServiceTask(
                () -> {
                    UiContext.get().vendaService().cancelarVendaAtual();
                    return UiContext.get().vendaService().obterOuIniciarVendaAberta();
                },
                venda -> {
                    applyVenda(venda, null);
                    descontoField.clear();
                    mostrarOk("Venda cancelada");
                    focarScan();
                },
                msg -> { PdvAudioFeedback.playError(); mostrarErro(msg); }
        );
    }

    // ----------------------------------------------------------------------
    // Render
    // ----------------------------------------------------------------------

    private void applyVenda(Venda venda, Long highlightProdutoId) {
        setBusy(false);
        List<PdvCartRow> rows = new ArrayList<>();
        Map<Long, Integer> novasQty = new HashMap<>();
        for (ItemVenda item : venda.itens()) {
            Produto produto = UiContext.get().produtoService().buscarPorId(item.produtoId());
            rows.add(PdvCartRow.from(item, produto));
            novasQty.put(item.produtoId(), item.quantidade());
        }
        cartRows.setAll(rows);
        qtyByProduto = novasQty;
        lblSubtotal.setText(BRL.format(venda.subtotal()));
        lblDesconto.setText(BRL.format(venda.desconto()));
        lblTotal.setText(BRL.format(venda.total()));
        ultimoTotal = venda.total();
        btnFinalizar.setDisable(venda.itens().isEmpty());
        atualizarContagem();
        if (highlightProdutoId != null) {
            for (int i = 0; i < cartRows.size(); i++) {
                if (cartRows.get(i).produtoId() == highlightProdutoId) {
                    tabelaCarrinho.getSelectionModel().select(i);
                    tabelaCarrinho.scrollTo(Math.max(0, i - 1));
                    break;
                }
            }
        }
    }

    private void atualizarContagem() {
        int totalItens = cartRows.stream().mapToInt(PdvCartRow::quantidade).sum();
        String texto = totalItens == 1 ? "1 item" : totalItens + " itens";
        itensCountLabel.setText(texto);
    }

    // ----------------------------------------------------------------------
    // Status discreto (não-bloqueante)
    // ----------------------------------------------------------------------

    private void mostrarPronto() {
        setStatus(modoLeitor
                        ? "● Aguardando leitura — escaneie a etiqueta"
                        : "Digite o código e clique em Adicionar (ou ENTER)",
                "pdv-status-ready");
        if (statusReset != null) {
            statusReset.stop();
        }
    }

    private void mostrarProcessando(String texto) {
        setStatus(texto, "pdv-status-busy");
        if (statusReset != null) {
            statusReset.stop();
        }
    }

    private void mostrarOk(String texto) {
        setStatus(texto, "pdv-status-ok");
        if (statusReset != null) {
            statusReset.playFromStart();
        }
    }

    private void mostrarErro(String texto) {
        setStatus("✕ " + texto, "pdv-status-error");
        if (statusReset != null) {
            statusReset.playFromStart();
        }
    }

    private void setStatus(String texto, String modifier) {
        scanStatus.setText(texto);
        scanStatus.getStyleClass().removeAll(
                "pdv-status-ready", "pdv-status-busy", "pdv-status-ok", "pdv-status-error");
        scanStatus.getStyleClass().add(modifier);
    }

    /** Devolve o foco ao campo unificado (usado por F2/F4 e após cada operação). */
    private void focarScan() {
        Platform.runLater(() -> {
            scanField.requestFocus();
            scanField.selectAll();
        });
    }

    // ----------------------------------------------------------------------
    // Infra
    // ----------------------------------------------------------------------

    private void configureTable() {
        TableColumn<PdvCartRow, String> colCodigo = new TableColumn<>("Código");
        colCodigo.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().codigo()));
        TableColumn<PdvCartRow, String> colNome = new TableColumn<>("Produto");
        colNome.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().nome()));
        TableColumn<PdvCartRow, String> colQtd = new TableColumn<>("Qtd");
        colQtd.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                String.valueOf(c.getValue().quantidade())));
        TableColumn<PdvCartRow, String> colUnit = new TableColumn<>("Unit.");
        colUnit.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().precoUnitarioFmt()));
        TableColumn<PdvCartRow, String> colTotal = new TableColumn<>("Total");
        colTotal.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().totalLinhaFmt()));
        tabelaCarrinho.getColumns().setAll(colCodigo, colNome, colQtd, colUnit, colTotal);
    }

    private interface ServiceCall<T> {
        T call() throws Exception;
    }

    private void runServiceTask(
            ServiceCall<Venda> call,
            java.util.function.Consumer<Venda> onSuccess,
            java.util.function.Consumer<String> onError
    ) {
        if (busy) {
            return;
        }
        setBusy(true);
        Task<Venda> task = new Task<>() {
            @Override
            protected Venda call() throws Exception {
                return call.call();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            try {
                onSuccess.accept(task.getValue());
            } catch (RuntimeException ex) {
                setBusy(false);
                onError.accept(ex.getMessage());
            }
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            setBusy(false);
            Throwable cause = task.getException();
            String msg = cause != null && cause.getMessage() != null ? cause.getMessage() : "Erro na operação";
            onError.accept(msg);
        }));
        Thread.startVirtualThread(task);
    }

    /**
     * Marca operações em andamento. Nunca desabilita o campo de scan: o leitor
     * precisa permanecer ativo e focado para bips consecutivos.
     */
    private void setBusy(boolean value) {
        busy = value;
        btnAplicarDesconto.setDisable(value);
        btnMenos.setDisable(value);
        btnMais.setDisable(value);
        btnRemoverItem.setDisable(value);
        btnCancelarVenda.setDisable(value);
    }

    private static BigDecimal parseDecimal(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Informe o valor do desconto");
        }
        String normalized = text.trim().replace(".", "").replace(',', '.');
        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor de desconto inválido");
        }
    }
}
