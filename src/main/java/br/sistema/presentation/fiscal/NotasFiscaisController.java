package br.sistema.presentation.fiscal;

import br.sistema.application.auth.Permissao;
import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.domain.model.fiscal.StatusNotaFiscal;
import br.sistema.domain.model.venda.Venda;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.shell.Refreshable;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class NotasFiscaisController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(NotasFiscaisController.class);

    @FXML
    private AppTableView<NotaFiscalRow> tabela;

    @FXML
    private AppButton btnReimprimir;

    @FXML
    private AppButton btnTentarEmitir;

    @FXML
    private AppButton btnAtualizar;

    @FXML
    private Label statusLabel;

    private final javafx.collections.ObservableList<NotaFiscalRow> rows =
            javafx.collections.FXCollections.observableArrayList();

    private NotaFiscalRow selectedRow;

    @FXML
    void initialize() {
        configureTable();
        tabela.setItems(rows);
        tabela.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, row) -> {
                    selectedRow = row;
                    atualizarBotoes();
                });
        btnReimprimir.setOnAction(e -> reimprimir());
        btnTentarEmitir.setOnAction(e -> tentarEmitir());
        btnAtualizar.setOnAction(e -> refresh());
        atualizarBotoes();
    }

    @Override
    public void refresh() {
        statusLabel.setText("Carregando…");
        Task<List<NotaFiscalRow>> task = new Task<>() {
            @Override
            protected List<NotaFiscalRow> call() {
                List<NotaFiscal> notas = UiContext.get().notaFiscalService().listarHistorico(100);
                List<NotaFiscalRow> result = new ArrayList<>();
                for (NotaFiscal nota : notas) {
                    long vendaNumero = UiContext.get().vendaNumero(nota.vendaId());
                    result.add(new NotaFiscalRow(nota, vendaNumero));
                }
                return result;
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            rows.setAll(task.getValue());
            statusLabel.setText(rows.size() + " nota(s)");
            atualizarBotoes();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable cause = task.getException();
            statusLabel.setText(cause != null && cause.getMessage() != null ? cause.getMessage() : "Erro ao carregar");
            log.warn("Falha ao listar notas fiscais", cause);
        }));
        Thread.startVirtualThread(task);
    }

    private void reimprimir() {
        if (selectedRow == null) {
            statusLabel.setText("Selecione uma nota");
            return;
        }
        if (selectedRow.statusEnum() != StatusNotaFiscal.EMITIDA) {
            statusLabel.setText("Reimpressão permitida apenas para nota EMITIDA");
            return;
        }
        executarAcao(() -> {
            UiContext.get().notaFiscalService().reimprimir(selectedRow.id());
            return "Reimpressão enviada — nota " + selectedRow.numeroProperty().get();
        });
    }

    private void tentarEmitir() {
        if (selectedRow == null) {
            statusLabel.setText("Selecione uma nota");
            return;
        }
        StatusNotaFiscal status = selectedRow.statusEnum();
        if (status == StatusNotaFiscal.EMITIDA) {
            statusLabel.setText("Nota já emitida");
            return;
        }
        executarAcao(() -> {
            Optional<NotaFiscal> emitida = UiContext.get().notaFiscalService()
                    .emitirParaVenda(selectedRow.vendaId());
            if (emitida.isPresent()) {
                return "Nota " + emitida.get().numero() + " emitida";
            }
            return "Emissão falhou — verifique status ERRO";
        });
    }

    private void executarAcao(java.util.concurrent.Callable<String> action) {
        statusLabel.setText("Processando…");
        btnReimprimir.setDisable(true);
        btnTentarEmitir.setDisable(true);
        Task<String> task = new Task<>() {
            @Override
            protected String call() throws Exception {
                return action.call();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            statusLabel.setText(task.getValue());
            refresh();
            liberarBotoes();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable cause = task.getException();
            statusLabel.setText(cause != null && cause.getMessage() != null ? cause.getMessage() : "Erro");
            liberarBotoes();
        }));
        Thread.startVirtualThread(task);
    }

    private void liberarBotoes() {
        btnReimprimir.setDisable(false);
        btnTentarEmitir.setDisable(false);
        atualizarBotoes();
    }

    private void atualizarBotoes() {
        boolean hasRow = selectedRow != null;
        boolean emitida = hasRow && selectedRow.statusEnum() == StatusNotaFiscal.EMITIDA;
        boolean podeTentar = hasRow && selectedRow.statusEnum() != StatusNotaFiscal.EMITIDA;
        btnReimprimir.setDisable(!emitida);
        btnTentarEmitir.setDisable(!podeTentar);
        boolean canEmit = UiContext.get().authorizationService().has(Permissao.EMITIR_NOTA);
        btnReimprimir.setVisible(canEmit);
        btnReimprimir.setManaged(canEmit);
        btnTentarEmitir.setVisible(canEmit);
        btnTentarEmitir.setManaged(canEmit);
    }

    private void configureTable() {
        TableColumn<NotaFiscalRow, String> colVenda = new TableColumn<>("Venda");
        colVenda.setCellValueFactory(c -> c.getValue().vendaNumeroProperty());
        TableColumn<NotaFiscalRow, String> colNumero = new TableColumn<>("Nota");
        colNumero.setCellValueFactory(c -> c.getValue().numeroProperty());
        TableColumn<NotaFiscalRow, String> colStatus = new TableColumn<>("Status");
        colStatus.setCellValueFactory(c -> c.getValue().statusProperty());
        TableColumn<NotaFiscalRow, String> colEmitida = new TableColumn<>("Emitida em");
        colEmitida.setCellValueFactory(c -> c.getValue().emitidaEmProperty());
        TableColumn<NotaFiscalRow, String> colChave = new TableColumn<>("Chave");
        colChave.setCellValueFactory(c -> c.getValue().chaveProperty());
        tabela.getColumns().setAll(colVenda, colNumero, colStatus, colEmitida, colChave);
    }
}
