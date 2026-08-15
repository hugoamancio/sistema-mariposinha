package br.sistema.presentation.venda;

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
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.util.Duration;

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
import java.util.Optional;

/**
 * Controlador do PDV (ponto de venda).
 *
 * <p>Fluxo de leitura de código de barras (bip): o campo de scan captura o texto
 * enviado pelo leitor (que funciona como teclado e termina com ENTER). Cada
 * leitura é enfileirada e processada em série, garantindo que bips rápidos e
 * consecutivos não gerem condições de corrida nem itens duplicados. O foco é
 * sempre devolvido ao campo, permitindo BIP → BIP → BIP sem usar o mouse.
 */
public class PdvController implements Refreshable {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
    private static final String STATUS_READY = "● Leitor pronto — escaneie ou digite o código";

    @FXML private BorderPane pdvRoot;
    @FXML private AppTextField scanField;
    @FXML private AppButton btnBuscar;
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

    /** Fila de códigos aguardando processamento (bips em sequência). */
    private final Deque<String> scanQueue = new ArrayDeque<>();
    private boolean scanRunning;
    private boolean busy;
    private BigDecimal ultimoTotal = BigDecimal.ZERO;
    private Map<Long, Integer> qtyByProduto = new HashMap<>();
    private PauseTransition statusReset;

    @FXML
    void initialize() {
        configureTable();
        tabelaCarrinho.setItems(cartRows);

        // ENTER do leitor (ou do usuário) dispara a leitura.
        scanField.setOnAction(e -> enqueueScan());

        btnBuscar.setOnAction(e -> abrirBusca());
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

        installShortcuts();
        refresh();
        Platform.runLater(scanField::requestFocus);
    }

    /** Atalhos de teclado do PDV, escopados a esta tela. */
    private void installShortcuts() {
        pdvRoot.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            switch (event.getCode()) {
                case F2 -> { focarScan(); event.consume(); }
                case F4 -> { abrirBusca(); event.consume(); }
                case F8 -> { onFinalizar(); event.consume(); }
                case ESCAPE -> {
                    if (scanField.getText() != null && !scanField.getText().isEmpty()) {
                        scanField.clear();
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
    // Leitura de código de barras (bip) — fila serializada
    // ----------------------------------------------------------------------

    private void enqueueScan() {
        String codigo = scanField.getText();
        // Limpa imediatamente: prepara o campo para o próximo bip e evita que um
        // ENTER duplicado do scanner reprocesse o mesmo código.
        scanField.clear();
        if (codigo == null || codigo.isBlank()) {
            return;
        }
        scanQueue.addLast(codigo.trim());
        if (!scanRunning) {
            processNextScan();
        }
        Platform.runLater(scanField::requestFocus);
    }

    private void processNextScan() {
        String codigo = scanQueue.pollFirst();
        if (codigo == null) {
            scanRunning = false;
            return;
        }
        scanRunning = true;
        mostrarProcessando("Consultando " + codigo + "…");

        Map<Long, Integer> antes = new HashMap<>(qtyByProduto);
        Task<Venda> task = new Task<>() {
            @Override
            protected Venda call() {
                return UiContext.get().vendaService().adicionarPorCodigoEscaneado(codigo);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            Venda venda = task.getValue();
            applyVenda(venda, null);
            PdvCartRow row = selecionarProdutoAlterado(antes);
            PdvAudioFeedback.playOk();
            if (row != null) {
                mostrarOk("✓ " + row.nome() + "  (x" + row.quantidade() + ")");
            } else {
                mostrarOk("✓ Produto adicionado");
            }
            Platform.runLater(scanField::requestFocus);
            processNextScan();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable cause = task.getException();
            String msg = cause != null && cause.getMessage() != null ? cause.getMessage() : "Falha na leitura";
            PdvAudioFeedback.playError();
            mostrarErro(msg);
            Platform.runLater(scanField::requestFocus);
            processNextScan();
        }));
        Thread.startVirtualThread(task);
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

    private void abrirBusca() {
        if (tabelaCarrinho.getScene() == null) {
            return;
        }
        PdvBuscaDialog.show(tabelaCarrinho.getScene().getWindow(), produtoId -> runServiceTask(
                () -> UiContext.get().vendaService().adicionarPorProdutoId(produtoId, 1),
                venda -> {
                    Map<Long, Integer> antes = new HashMap<>(qtyByProduto);
                    applyVenda(venda, null);
                    PdvCartRow row = selecionarProdutoAlterado(antes);
                    PdvAudioFeedback.playOk();
                    mostrarOk(row != null ? "✓ " + row.nome() + "  (x" + row.quantidade() + ")" : "✓ Produto adicionado");
                    focarScan();
                },
                msg -> { PdvAudioFeedback.playError(); mostrarErro(msg); }
        ));
    }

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

    private void onFinalizar() {
        if (busy || cartRows.isEmpty()) {
            return;
        }
        if (tabelaCarrinho.getScene() == null) {
            return;
        }
        BigDecimal total = ultimoTotal.signum() > 0 ? ultimoTotal : BigDecimal.ZERO;
        PagamentoDialogController.show(tabelaCarrinho.getScene().getWindow(), total, resultado -> {
            if (resultado.sucesso()) {
                PdvAudioFeedback.playOk();
                // A venda JÁ foi salva pelo diálogo de pagamento. Perguntamos sobre o
                // recibo e só então limpamos o carrinho — sem re-registrar a venda.
                perguntarImpressaoRecibo(resultado.venda(), resultado.mensagem());
                descontoField.clear();
                refresh(); // abre nova venda vazia (a anterior foi concluída) → limpa o carrinho
            }
            focarScan();
        });
    }

    /** Passo 2 do fluxo: pergunta se deseja imprimir o recibo (não bloqueia re-registro). */
    private void perguntarImpressaoRecibo(Venda venda, String mensagemVenda) {
        if (venda == null) {
            mostrarOk(mensagemVenda != null ? mensagemVenda : "✓ Venda concluída");
            return;
        }
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Recibo");
        alert.setHeaderText(mensagemVenda != null ? mensagemVenda : ("Venda #" + venda.numero() + " concluída"));
        alert.setContentText("Deseja imprimir o recibo?");
        ButtonType sim = new ButtonType("Sim, imprimir", ButtonBar.ButtonData.OK_DONE);
        ButtonType nao = new ButtonType("Não imprimir", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(nao, sim);

        Optional<ButtonType> escolha = alert.showAndWait();
        if (escolha.isPresent() && escolha.get() == sim) {
            gerarRecibo(venda);
        } else {
            mostrarOk(mensagemVenda != null ? mensagemVenda : "✓ Venda concluída");
        }
    }

    private void gerarRecibo(Venda venda) {
        try {
            Path dir = Path.of(System.getProperty("user.home"), "Documents", "Sistema", "recibos");
            Files.createDirectories(dir);
            Path arquivo = dir.resolve("recibo-venda-" + venda.numero() + ".pdf");
            ReciboPdfGenerator.gerar(venda, this::nomeProduto, arquivo);
            abrirArquivo(arquivo);
            mostrarOk("✓ Recibo gerado: " + arquivo.getFileName());
        } catch (RuntimeException | IOException ex) {
            // A venda já está registrada — informamos apenas o erro de impressão.
            mostrarErro("Venda concluída, mas houve erro ao imprimir o recibo: " + ex.getMessage());
        }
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
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Cancelar venda");
        alert.setHeaderText(null);
        alert.setContentText("Cancelar venda atual?");
        alert.showAndWait().filter(r -> r == ButtonType.OK).ifPresent(r -> runServiceTask(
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
        ));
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
        setStatus(STATUS_READY, "pdv-status-ready");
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

    private void focarScan() {
        Platform.runLater(scanField::requestFocus);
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
