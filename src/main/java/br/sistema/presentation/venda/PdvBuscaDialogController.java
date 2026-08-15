package br.sistema.presentation.venda;

import br.sistema.domain.model.produto.Produto;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;

import java.util.List;
import java.util.function.BooleanSupplier;

public class PdvBuscaDialogController {

    @FXML
    private AppTextField searchField;

    @FXML
    private AppButton btnPesquisar;

    @FXML
    private AppTableView<PdvBuscaRow> tabela;

    @FXML
    private AppButton btnCancelar;

    @FXML
    private AppButton btnAdicionar;

    @FXML
    private Label statusLabel;

    private final ObservableList<PdvBuscaRow> rows = FXCollections.observableArrayList();
    private Runnable onAdicionar = () -> {};
    private BooleanSupplier onCancelar = () -> true;

    @FXML
    void initialize() {
        configureTable();
        tabela.setItems(rows);
        btnPesquisar.setOnAction(e -> pesquisar());
        searchField.setOnAction(e -> pesquisar());
        btnCancelar.setOnAction(e -> onCancelar.getAsBoolean());
        btnAdicionar.setOnAction(e -> {
            PdvBuscaRow selected = tabela.getSelectionModel().getSelectedItem();
            if (selected == null) {
                statusLabel.setText("Selecione um produto");
                return;
            }
            if (!selected.vendavel()) {
                statusLabel.setText("Produto não disponível para venda");
                return;
            }
            onAdicionar.run();
        });
        pesquisar();
    }

    void preparar(Runnable onAdicionar, BooleanSupplier onCancelar) {
        this.onAdicionar = onAdicionar != null ? onAdicionar : () -> {};
        this.onCancelar = onCancelar != null ? onCancelar : () -> true;
    }

    PdvBuscaRow selectedRow() {
        return tabela.getSelectionModel().getSelectedItem();
    }

    private void pesquisar() {
        String termo = searchField.getText();
        statusLabel.setText("Buscando...");
        Task<List<PdvBuscaRow>> task = new Task<>() {
            @Override
            protected List<PdvBuscaRow> call() {
                List<Produto> produtos = UiContext.get().produtoService().listar(termo);
                return produtos.stream().map(PdvBuscaRow::from).toList();
            }
        };
        task.setOnSucceeded(e -> javafx.application.Platform.runLater(() -> {
            rows.setAll(task.getValue());
            statusLabel.setText(rows.size() + " produto(s)");
        }));
        task.setOnFailed(e -> javafx.application.Platform.runLater(() -> statusLabel.setText("Erro na busca")));
        Thread.startVirtualThread(task);
    }

    private void configureTable() {
        TableColumn<PdvBuscaRow, String> colCodigo = new TableColumn<>("Código");
        colCodigo.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().codigo()));
        TableColumn<PdvBuscaRow, String> colNome = new TableColumn<>("Nome");
        colNome.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().nome()));
        TableColumn<PdvBuscaRow, String> colPreco = new TableColumn<>("Preço");
        colPreco.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().precoFmt()));
        TableColumn<PdvBuscaRow, String> colQtd = new TableColumn<>("Qtd");
        colQtd.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                String.valueOf(c.getValue().quantidade())));
        tabela.getColumns().setAll(colCodigo, colNome, colPreco, colQtd);
        tabela.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(PdvBuscaRow item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    getStyleClass().remove("pdv-busca-nao-vendavel");
                    return;
                }
                if (!item.vendavel()) {
                    if (!getStyleClass().contains("pdv-busca-nao-vendavel")) {
                        getStyleClass().add("pdv-busca-nao-vendavel");
                    }
                } else {
                    getStyleClass().remove("pdv-busca-nao-vendavel");
                }
            }
        });
    }
}
