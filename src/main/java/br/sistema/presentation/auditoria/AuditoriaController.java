package br.sistema.presentation.auditoria;

import br.sistema.application.dto.AuditoriaFiltro;
import br.sistema.application.dto.AuditoriaLinha;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import br.sistema.presentation.shell.Refreshable;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Tela de Auditoria: exibe os registros de atividade do sistema (que já são
 * gravados pelos serviços) com filtros de período, ação e texto livre.
 */
public class AuditoriaController implements Refreshable {

    private static final DateTimeFormatter DATA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final int LIMITE = 500;
    private static final String ACAO_TODAS = "Todas as ações";

    private static final List<String> ACOES = List.of(
            ACAO_TODAS,
            "LOGIN", "LOGOUT", "LOGIN_FALHA",
            "PRODUTO_CRIADO", "PRODUTO_ATUALIZADO", "PRODUTO_INATIVADO",
            "ESTOQUE_ENTRADA", "ESTOQUE_SAIDA", "ESTOQUE_AJUSTE",
            "ESTOQUE_TRANSFERENCIA", "ESTOQUE_INVENTARIO",
            "VENDA_INICIADA", "VENDA_ITEM_ADICIONADO", "VENDA_ITEM_REMOVIDO",
            "VENDA_DESCONTO", "VENDA_CANCELADA", "VENDA_PAGAMENTO", "VENDA_CONCLUIDA",
            "NOTA_FISCAL_EMITIDA", "ETIQUETA_GERADA", "ETIQUETA_IMPRESSA", "ETIQUETA_REIMPRESSA",
            "RELATORIO_GERADO", "BACKUP_MANUAL", "BACKUP_AUTOMATICO", "BACKUP_FALHA");

    private enum Periodo {
        HOJE("Hoje"), SETE("Últimos 7 dias"), TRINTA("Últimos 30 dias"),
        ESTE_MES("Este mês"), TUDO("Tudo");

        final String label;
        Periodo(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    @FXML private ComboBox<Periodo> cmbPeriodo;
    @FXML private ComboBox<String> cmbAcao;
    @FXML private AppTextField buscaField;
    @FXML private AppButton btnAtualizar;
    @FXML private AppTableView<AuditoriaLinha> tabela;
    @FXML private Label statusLabel;

    private final ObservableList<AuditoriaLinha> rows = FXCollections.observableArrayList();
    private List<AuditoriaLinha> ultimoResultado = List.of();
    private PauseTransition buscaDebounce;

    @FXML
    void initialize() {
        configureTable();
        tabela.setItems(rows);

        cmbPeriodo.setItems(FXCollections.observableArrayList(Periodo.values()));
        cmbPeriodo.getSelectionModel().select(Periodo.SETE);
        cmbAcao.setItems(FXCollections.observableArrayList(ACOES));
        cmbAcao.getSelectionModel().selectFirst();

        cmbPeriodo.valueProperty().addListener((o, a, b) -> refresh());
        cmbAcao.valueProperty().addListener((o, a, b) -> refresh());
        btnAtualizar.setOnAction(e -> refresh());

        buscaDebounce = new PauseTransition(Duration.millis(300));
        buscaDebounce.setOnFinished(e -> aplicarFiltroTexto());
        buscaField.textProperty().addListener((o, a, b) -> buscaDebounce.playFromStart());
    }

    @Override
    public void refresh() {
        AuditoriaFiltro filtro = montarFiltro();
        statusLabel.setText("Carregando…");
        Task<List<AuditoriaLinha>> task = new Task<>() {
            @Override
            protected List<AuditoriaLinha> call() {
                return UiContext.get().auditoriaConsultaService().listar(filtro, LIMITE);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            ultimoResultado = task.getValue();
            aplicarFiltroTexto();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable ex = task.getException();
            statusLabel.setText(ex != null && ex.getMessage() != null ? ex.getMessage() : "Erro ao carregar auditoria");
            rows.clear();
        }));
        Thread.startVirtualThread(task);
    }

    private AuditoriaFiltro montarFiltro() {
        Periodo periodo = cmbPeriodo.getValue() != null ? cmbPeriodo.getValue() : Periodo.SETE;
        LocalDate hoje = LocalDate.now();
        Optional<LocalDate> inicio;
        Optional<LocalDate> fim = Optional.of(hoje);
        switch (periodo) {
            case HOJE -> inicio = Optional.of(hoje);
            case SETE -> inicio = Optional.of(hoje.minusDays(6));
            case TRINTA -> inicio = Optional.of(hoje.minusDays(29));
            case ESTE_MES -> inicio = Optional.of(hoje.withDayOfMonth(1));
            default -> { inicio = Optional.empty(); fim = Optional.empty(); }
        }
        String acao = cmbAcao.getValue();
        Optional<String> acaoFiltro = (acao == null || ACAO_TODAS.equals(acao))
                ? Optional.empty() : Optional.of(acao);
        return new AuditoriaFiltro(inicio, fim, acaoFiltro, Optional.empty());
    }

    /** Filtro de texto livre (client-side) sobre o resultado já carregado. */
    private void aplicarFiltroTexto() {
        String termo = buscaField.getText() == null ? "" : buscaField.getText().trim().toLowerCase();
        List<AuditoriaLinha> filtrado = ultimoResultado.stream()
                .filter(l -> termo.isEmpty() || contemTexto(l, termo))
                .toList();
        rows.setAll(filtrado);
        statusLabel.setText(filtrado.isEmpty() ? "Nenhum registro encontrado" : filtrado.size() + " registro(s)");
    }

    private boolean contemTexto(AuditoriaLinha l, String termo) {
        return (l.acao() != null && l.acao().toLowerCase().contains(termo))
                || l.usuarioLogin().map(s -> s.toLowerCase().contains(termo)).orElse(false)
                || l.entidade().map(s -> s.toLowerCase().contains(termo)).orElse(false)
                || l.detalhes().map(s -> s.toLowerCase().contains(termo)).orElse(false)
                || (l.entidadeId().isPresent() && String.valueOf(l.entidadeId().get()).contains(termo));
    }

    private void configureTable() {
        TableColumn<AuditoriaLinha, String> colData = new TableColumn<>("Data/hora");
        colData.setCellValueFactory(c -> new SimpleStringProperty(DATA.format(c.getValue().criadoEm())));
        colData.setPrefWidth(150);
        TableColumn<AuditoriaLinha, String> colUsuario = new TableColumn<>("Usuário");
        colUsuario.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().usuarioLogin().orElse("—")));
        colUsuario.setPrefWidth(120);
        TableColumn<AuditoriaLinha, String> colAcao = new TableColumn<>("Ação");
        colAcao.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().acao()));
        colAcao.setPrefWidth(170);
        TableColumn<AuditoriaLinha, String> colEntidade = new TableColumn<>("Entidade");
        colEntidade.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().entidade().orElse("—")));
        colEntidade.setPrefWidth(110);
        TableColumn<AuditoriaLinha, String> colId = new TableColumn<>("ID");
        colId.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().entidadeId().map(String::valueOf).orElse("—")));
        colId.setPrefWidth(70);
        TableColumn<AuditoriaLinha, String> colResultado = new TableColumn<>("Resultado");
        colResultado.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().resultado()));
        colResultado.setPrefWidth(90);
        TableColumn<AuditoriaLinha, String> colDetalhes = new TableColumn<>("Detalhes");
        colDetalhes.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().detalhes().orElse("")));
        colDetalhes.setPrefWidth(280);
        tabela.getColumns().setAll(colData, colUsuario, colAcao, colEntidade, colId, colResultado, colDetalhes);
    }
}
