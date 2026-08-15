package br.sistema.presentation.fiscal;

import br.sistema.application.auth.Permissao;
import br.sistema.application.port.fiscal.FiscalEmissorPort;
import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.domain.model.fiscal.StatusNotaFiscal;
import br.sistema.domain.model.venda.Venda;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.shell.Refreshable;
import br.sistema.reports.NotaFiscalPdfGenerator;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.stage.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Histórico de notas fiscais.
 *
 * <p>A tela cobre explicitamente todos os estados: carregando, sem notas, notas
 * encontradas, erro de comunicação e configuração fiscal ausente. Nenhum erro é
 * silencioso e nenhuma mensagem técnica (stack trace, nome de classe, SQL)
 * chega ao operador — o detalhe vai para o log.
 */
public class NotasFiscaisController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(NotasFiscaisController.class);

    @FXML private AppTableView<NotaFiscalRow> tabela;
    @FXML private AppButton btnGerarPdf;
    @FXML private AppButton btnReimprimir;
    @FXML private AppButton btnTentarEmitir;
    @FXML private AppButton btnAtualizar;
    @FXML private Label statusLabel;
    @FXML private Label resumoLabel;
    @FXML private Label avisoConfiguracaoLabel;

    private final javafx.collections.ObservableList<NotaFiscalRow> rows =
            javafx.collections.FXCollections.observableArrayList();

    private final Label placeholder = new Label();
    private NotaFiscalRow selectedRow;
    private boolean carregando;

    @FXML
    void initialize() {
        configureTable();
        tabela.setItems(rows);
        placeholder.getStyleClass().add("app-label-muted");
        placeholder.setWrapText(true);
        tabela.setPlaceholder(placeholder);

        tabela.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, row) -> {
                    selectedRow = row;
                    atualizarBotoes();
                });
        btnGerarPdf.setOnAction(e -> gerarPdf());
        btnReimprimir.setOnAction(e -> reimprimir());
        btnTentarEmitir.setOnAction(e -> tentarEmitir());
        btnAtualizar.setOnAction(e -> refresh());

        aplicarAvisoConfiguracao();
        atualizarBotoes();
    }

    /**
     * Se o emissor configurado não fala com a SEFAZ, dizemos isso na cara: uma
     * lista vazia sem explicação é o que fazia a tela parecer quebrada.
     */
    private void aplicarAvisoConfiguracao() {
        try {
            FiscalEmissorPort.StatusIntegracaoFiscal status =
                    UiContext.get().notaFiscalService().statusIntegracao();
            boolean mostrar = !status.integracaoReal();
            avisoConfiguracaoLabel.setText(status.descricao());
            avisoConfiguracaoLabel.setVisible(mostrar);
            avisoConfiguracaoLabel.setManaged(mostrar);
        } catch (RuntimeException ex) {
            log.warn("Não foi possível ler o status da integração fiscal", ex);
            avisoConfiguracaoLabel.setVisible(false);
            avisoConfiguracaoLabel.setManaged(false);
        }
    }

    @Override
    public void refresh() {
        if (carregando) {
            return;
        }
        carregando = true;
        placeholder.setText("Carregando notas fiscais…");
        statusLabel.setText("Carregando…");
        resumoLabel.setText("");
        btnAtualizar.setDisable(true);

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
            carregando = false;
            btnAtualizar.setDisable(false);
            rows.setAll(task.getValue());
            if (rows.isEmpty()) {
                placeholder.setText(
                        "Nenhuma nota fiscal ainda. As notas são geradas automaticamente ao concluir uma venda.");
                statusLabel.setText("");
                resumoLabel.setText("Nenhuma nota");
            } else {
                statusLabel.setText("");
                resumoLabel.setText(resumo());
            }
            atualizarBotoes();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            carregando = false;
            btnAtualizar.setDisable(false);
            rows.clear();
            Throwable cause = task.getException();
            log.warn("Falha ao listar notas fiscais", cause);
            placeholder.setText("Não foi possível carregar as notas fiscais.");
            statusLabel.setText("Não foi possível carregar as notas fiscais. Tente novamente.");
            resumoLabel.setText("");
            atualizarBotoes();
        }));
        Thread.startVirtualThread(task);
    }

    private String resumo() {
        long emitidas = rows.stream().filter(r -> r.statusEnum() == StatusNotaFiscal.EMITIDA).count();
        long erros = rows.stream().filter(r -> r.statusEnum() == StatusNotaFiscal.ERRO).count();
        long pendentes = rows.stream().filter(r -> r.statusEnum() == StatusNotaFiscal.PENDENTE).count();
        StringBuilder sb = new StringBuilder(rows.size() + " nota(s)");
        if (emitidas > 0) {
            sb.append("  ·  ").append(emitidas).append(" autorizada(s)");
        }
        if (pendentes > 0) {
            sb.append("  ·  ").append(pendentes).append(" em processamento");
        }
        if (erros > 0) {
            sb.append("  ·  ").append(erros).append(" rejeitada(s)");
        }
        return sb.toString();
    }

    private void reimprimir() {
        if (selectedRow == null) {
            statusLabel.setText("Selecione uma nota para reimprimir.");
            return;
        }
        if (selectedRow.statusEnum() != StatusNotaFiscal.EMITIDA) {
            statusLabel.setText("Só é possível reimprimir uma nota autorizada.");
            return;
        }
        String numero = selectedRow.numeroProperty().get();
        executarAcao(
                () -> {
                    UiContext.get().notaFiscalService().reimprimir(selectedRow.id());
                    return "✓ Nota " + numero + " enviada para reimpressão";
                },
                "Não foi possível reimprimir a nota. Verifique a impressora e tente novamente.");
    }

    private void tentarEmitir() {
        if (selectedRow == null) {
            statusLabel.setText("Selecione uma nota para tentar emitir.");
            return;
        }
        if (selectedRow.statusEnum() == StatusNotaFiscal.EMITIDA) {
            statusLabel.setText("Esta nota já está autorizada.");
            return;
        }
        long vendaId = selectedRow.vendaId();
        executarAcao(
                () -> {
                    Optional<NotaFiscal> emitida =
                            UiContext.get().notaFiscalService().emitirParaVenda(vendaId);
                    return emitida
                            .map(n -> "✓ Nota " + n.numero() + " autorizada")
                            .orElse("A emissão foi rejeitada. A nota permanece com status ERRO — "
                                    + "confira os dados da venda e tente novamente.");
                },
                "Não foi possível emitir a nota fiscal. Tente novamente.");
    }

    /** Gera o PDF da nota selecionada e o abre. Não altera nada no banco. */
    private void gerarPdf() {
        if (selectedRow == null) {
            statusLabel.setText("Selecione uma nota para gerar o PDF.");
            return;
        }
        long vendaId = selectedRow.vendaId();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Salvar nota fiscal em PDF");
        chooser.setInitialFileName("nota-" + selectedRow.numeroProperty().get() + ".pdf");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        File destino = chooser.showSaveDialog(tabela.getScene() != null ? tabela.getScene().getWindow() : null);
        if (destino == null) {
            return;
        }
        statusLabel.setText("Gerando PDF da nota…");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                NotaFiscal nota = UiContext.get().notaFiscalService().obterPorVenda(vendaId)
                        .orElseThrow(() -> new IllegalStateException("Nota não encontrada para a venda."));
                Venda venda = UiContext.get().buscarVenda(vendaId).orElse(null);
                long numero = venda != null ? venda.numero() : UiContext.get().vendaNumero(vendaId);
                NotaFiscalPdfGenerator.gerar(nota, venda, numero,
                        NotasFiscaisController::nomeProduto, destino.toPath());
                return null;
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            statusLabel.setText("✓ PDF da nota gerado: " + destino.getName());
            abrirArquivo(destino);
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable cause = task.getException();
            log.warn("Falha ao gerar PDF da nota", cause);
            statusLabel.setText(cause != null && cause.getMessage() != null
                    ? cause.getMessage() : "Não foi possível gerar o PDF da nota.");
        }));
        Thread.startVirtualThread(task);
    }

    private static String nomeProduto(long produtoId) {
        try {
            return UiContext.get().produtoService().buscarPorId(produtoId).nome();
        } catch (RuntimeException e) {
            return "Produto " + produtoId;
        }
    }

    private void abrirArquivo(File arquivo) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(arquivo);
            }
        } catch (Exception e) {
            log.warn("Não foi possível abrir o PDF automaticamente: {}", e.getMessage());
        }
    }

    /**
     * Executa uma ação em segundo plano. Falhas viram mensagem compreensível:
     * a mensagem de negócio quando existir, caso contrário o texto de fallback.
     */
    private void executarAcao(java.util.concurrent.Callable<String> action, String erroGenerico) {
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
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable cause = task.getException();
            log.warn("Falha em operação de nota fiscal", cause);
            statusLabel.setText(mensagemAmigavel(cause, erroGenerico));
            atualizarBotoes();
        }));
        Thread.startVirtualThread(task);
    }

    /**
     * Mensagens de regra de negócio ({@link IllegalArgumentException}) são
     * escritas para o operador e podem ser exibidas. Qualquer outra falha é
     * técnica: vira o texto genérico e o detalhe fica no log.
     */
    private static String mensagemAmigavel(Throwable cause, String erroGenerico) {
        if (cause instanceof IllegalArgumentException && cause.getMessage() != null
                && !cause.getMessage().isBlank()) {
            return cause.getMessage();
        }
        return erroGenerico;
    }

    private void atualizarBotoes() {
        boolean canEmit = UiContext.get().authorizationService().has(Permissao.EMITIR_NOTA);
        btnReimprimir.setVisible(canEmit);
        btnReimprimir.setManaged(canEmit);
        btnTentarEmitir.setVisible(canEmit);
        btnTentarEmitir.setManaged(canEmit);

        boolean hasRow = selectedRow != null;
        StatusNotaFiscal status = hasRow ? selectedRow.statusEnum() : null;
        btnGerarPdf.setDisable(!hasRow);
        btnReimprimir.setDisable(!canEmit || status != StatusNotaFiscal.EMITIDA);
        btnTentarEmitir.setDisable(!canEmit || !hasRow || status == StatusNotaFiscal.EMITIDA);
    }

    private void configureTable() {
        TableColumn<NotaFiscalRow, String> colVenda = new TableColumn<>("Venda");
        colVenda.setCellValueFactory(c -> c.getValue().vendaNumeroProperty());
        colVenda.setPrefWidth(90);

        TableColumn<NotaFiscalRow, String> colNumero = new TableColumn<>("Nota");
        colNumero.setCellValueFactory(c -> c.getValue().numeroProperty());
        colNumero.setPrefWidth(120);

        TableColumn<NotaFiscalRow, String> colStatus = new TableColumn<>("Situação");
        colStatus.setCellValueFactory(c -> c.getValue().statusProperty());
        colStatus.setPrefWidth(150);
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean empty) {
                super.updateItem(valor, empty);
                getStyleClass().removeAll("badge-success", "badge-warning", "badge-danger", "badge-neutral");
                if (empty || valor == null) {
                    setText(null);
                    return;
                }
                StatusNotaFiscal status = StatusNotaFiscal.valueOf(valor);
                setText(rotuloDe(status));
                getStyleClass().add(estiloDe(status));
            }
        });

        TableColumn<NotaFiscalRow, String> colEmitida = new TableColumn<>("Emitida em");
        colEmitida.setCellValueFactory(c -> c.getValue().emitidaEmProperty());
        colEmitida.setPrefWidth(150);

        TableColumn<NotaFiscalRow, String> colChave = new TableColumn<>("Chave de acesso");
        colChave.setCellValueFactory(c -> c.getValue().chaveProperty());
        colChave.setPrefWidth(200);

        tabela.getColumns().setAll(colVenda, colNumero, colStatus, colEmitida, colChave);
    }

    private static String rotuloDe(StatusNotaFiscal status) {
        return switch (status) {
            case EMITIDA -> "Autorizada";
            case PENDENTE -> "Em processamento";
            case ERRO -> "Rejeitada";
            case CANCELADA -> "Cancelada";
        };
    }

    private static String estiloDe(StatusNotaFiscal status) {
        return switch (status) {
            case EMITIDA -> "badge-success";
            case PENDENTE -> "badge-warning";
            case ERRO -> "badge-danger";
            case CANCELADA -> "badge-neutral";
        };
    }
}
