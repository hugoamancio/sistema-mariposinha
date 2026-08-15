package br.sistema.presentation.venda;

import br.sistema.application.service.VendaService;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Venda;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import br.sistema.presentation.shell.Refreshable;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PdvController implements Refreshable {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));

    @FXML
    private AppTextField scanField;

    @FXML
    private AppButton btnBuscar;

    @FXML
    private Label statusLabel;

    @FXML
    private AppTableView<PdvCartRow> tabelaCarrinho;

    @FXML
    private Label lblSubtotal;

    @FXML
    private Label lblDesconto;

    @FXML
    private Label lblTotal;

    @FXML
    private AppTextField descontoField;

    @FXML
    private AppButton btnAplicarDesconto;

    @FXML
    private AppButton btnRemoverItem;

    @FXML
    private AppButton btnCancelarVenda;

    @FXML
    private AppButton btnFinalizar;

    private final javafx.collections.ObservableList<PdvCartRow> cartRows =
            javafx.collections.FXCollections.observableArrayList();

    private boolean busy;
    private BigDecimal ultimoTotal = BigDecimal.ZERO;

    @FXML
    void initialize() {
        configureTable();
        tabelaCarrinho.setItems(cartRows);
        scanField.setOnAction(e -> processarScan());
        btnBuscar.setOnAction(e -> abrirBusca());
        btnAplicarDesconto.setOnAction(e -> aplicarDesconto());
        btnRemoverItem.setOnAction(e -> removerItem());
        btnCancelarVenda.setOnAction(e -> cancelarVenda());
        btnFinalizar.setOnAction(e -> onFinalizar());
        btnFinalizar.setDisable(true);
        cartRows.addListener((javafx.collections.ListChangeListener.Change<? extends PdvCartRow> c) ->
                btnFinalizar.setDisable(cartRows.isEmpty()));
        scanField.addEventFilter(KeyEvent.KEY_PRESSED, this::handlePdvShortcut);
        tabelaCarrinho.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                incrementarSelecionado();
            }
        });
        refresh();
        Platform.runLater(scanField::requestFocus);
    }

    @Override
    public void refresh() {
        runServiceTask(() -> UiContext.get().vendaService().obterOuIniciarVendaAberta(), this::applyVenda, "Erro ao carregar venda");
    }

    private void processarScan() {
        String codigo = scanField.getText();
        if (codigo == null || codigo.isBlank()) {
            return;
        }
        setBusy(true);
        runServiceTask(
                () -> UiContext.get().vendaService().adicionarPorCodigoBarras(codigo.trim()),
                venda -> {
                    PdvAudioFeedback.playOk();
                    scanField.clear();
                    applyVenda(venda);
                    statusLabel.setText("Item adicionado");
                    Platform.runLater(scanField::requestFocus);
                },
                msg -> {
                    PdvAudioFeedback.playError();
                    statusLabel.setText(msg);
                    scanField.clear();
                    Platform.runLater(scanField::requestFocus);
                }
        );
    }

    private void abrirBusca() {
        if (tabelaCarrinho.getScene() == null) {
            return;
        }
        PdvBuscaDialog.show(tabelaCarrinho.getScene().getWindow(), produtoId -> runServiceTask(
                () -> UiContext.get().vendaService().adicionarPorProdutoId(produtoId, 1),
                venda -> {
                    PdvAudioFeedback.playOk();
                    applyVenda(venda);
                    statusLabel.setText("Item adicionado");
                    Platform.runLater(scanField::requestFocus);
                },
                msg -> {
                    PdvAudioFeedback.playError();
                    statusLabel.setText(msg);
                }
        ));
    }

    private void removerItem() {
        PdvCartRow selected = tabelaCarrinho.getSelectionModel().getSelectedItem();
        if (selected == null) {
            statusLabel.setText("Selecione um item");
            return;
        }
        runServiceTask(
                () -> UiContext.get().vendaService().removerItem(selected.itemId()),
                this::applyVenda,
                msg -> {
                    PdvAudioFeedback.playError();
                    statusLabel.setText(msg);
                }
        );
    }

    private void incrementarSelecionado() {
        PdvCartRow selected = tabelaCarrinho.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        int novaQty = selected.quantidade() + 1;
        runServiceTask(
                () -> UiContext.get().vendaService().alterarQuantidadeItem(selected.itemId(), novaQty),
                venda -> {
                    PdvAudioFeedback.playOk();
                    applyVenda(venda);
                    Platform.runLater(scanField::requestFocus);
                },
                msg -> {
                    PdvAudioFeedback.playError();
                    statusLabel.setText(msg);
                }
        );
    }

    private void aplicarDesconto() {
        try {
            BigDecimal desconto = parseDecimal(descontoField.getText());
            runServiceTask(
                    () -> UiContext.get().vendaService().aplicarDescontoVenda(desconto),
                    this::applyVenda,
                    msg -> {
                        PdvAudioFeedback.playError();
                        statusLabel.setText(msg);
                    }
            );
        } catch (IllegalArgumentException e) {
            statusLabel.setText(e.getMessage());
            PdvAudioFeedback.playError();
        }
    }

    private void handlePdvShortcut(KeyEvent event) {
        if (event.getCode() == KeyCode.F2) {
            onFinalizar();
            event.consume();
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
        PagamentoDialogController.show(tabelaCarrinho.getScene().getWindow(), total, (success, message) -> {
            if (success) {
                PdvAudioFeedback.playOk();
                descontoField.clear();
                refresh();
                statusLabel.setText(message != null ? message : "Venda concluída");
                Platform.runLater(scanField::requestFocus);
            } else {
                Platform.runLater(scanField::requestFocus);
            }
        });
    }

    private void cancelarVenda() {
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
                    applyVenda(venda);
                    statusLabel.setText("Venda cancelada");
                    Platform.runLater(scanField::requestFocus);
                },
                msg -> {
                    PdvAudioFeedback.playError();
                    statusLabel.setText(msg);
                }
        ));
    }

    private void applyVenda(Venda venda) {
        setBusy(false);
        List<PdvCartRow> rows = new ArrayList<>();
        for (ItemVenda item : venda.itens()) {
            Produto produto = UiContext.get().produtoService().buscarPorId(item.produtoId());
            rows.add(PdvCartRow.from(item, produto));
        }
        cartRows.setAll(rows);
        lblSubtotal.setText(BRL.format(venda.subtotal()));
        lblDesconto.setText(BRL.format(venda.desconto()));
        lblTotal.setText(BRL.format(venda.total()));
        ultimoTotal = venda.total();
        btnFinalizar.setDisable(venda.itens().isEmpty());
    }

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

    private void runServiceTask(ServiceCall<Venda> call, java.util.function.Consumer<Venda> onSuccess, String errorPrefix) {
        runServiceTask(call, onSuccess, msg -> statusLabel.setText(errorPrefix));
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
        statusLabel.setText("Processando...");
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

    private void setBusy(boolean value) {
        busy = value;
        scanField.setDisable(value);
        btnBuscar.setDisable(value);
        btnAplicarDesconto.setDisable(value);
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
