package br.sistema.presentation.configuracao;

import br.sistema.application.service.BackupService;
import br.sistema.domain.model.fiscal.AmbienteFiscal;
import br.sistema.domain.model.fiscal.Emitente;
import br.sistema.domain.model.fiscal.RegimeTributario;
import br.sistema.domain.model.fiscal.UnidadeFederativa;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTextField;
import br.sistema.presentation.shell.Refreshable;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.stage.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Tela de Configurações.
 *
 * <p>Contém apenas manutenção da instalação (backup/restauração). A consulta de
 * Auditoria vive na sua própria área do menu — não é mais duplicada aqui — e a
 * seção "Sobre" foi removida por não ser usada em nenhum fluxo.
 */
public final class ConfiguracoesController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(ConfiguracoesController.class);

    @FXML private Label backupDirLabel;
    @FXML private Label ultimoBackupLabel;
    @FXML private AppButton btnExecutarBackup;
    @FXML private ProgressIndicator backupProgress;
    @FXML private Label backupStatusLabel;

    @FXML private AppButton btnExportarExcel;
    @FXML private ProgressIndicator exportProgress;
    @FXML private Label exportStatusLabel;

    @FXML private Label fiscalResumoLabel;
    @FXML private Label fiscalPendenciasLabel;
    @FXML private AppTextField cnpjField;
    @FXML private AppTextField razaoSocialField;
    @FXML private AppTextField nomeFantasiaField;
    @FXML private AppTextField inscricaoEstadualField;
    @FXML private ComboBox<RegimeTributario> regimeCombo;
    @FXML private ComboBox<AmbienteFiscal> ambienteCombo;
    @FXML private AppTextField serieField;
    @FXML private AppTextField logradouroField;
    @FXML private AppTextField numeroField;
    @FXML private AppTextField complementoField;
    @FXML private AppTextField bairroField;
    @FXML private AppTextField municipioField;
    @FXML private AppTextField codigoIbgeField;
    @FXML private ComboBox<UnidadeFederativa> ufCombo;
    @FXML private AppTextField cepField;
    @FXML private AppButton btnSalvarFiscal;
    @FXML private Label fiscalStatusLabel;

    @FXML
    void initialize() {
        Path dir = UiContext.get().backupService().resolverDiretorioBackup();
        backupDirLabel.setText(dir.toAbsolutePath().toString());
        atualizarUltimoBackup(dir);

        regimeCombo.getItems().addAll(RegimeTributario.values());
        ambienteCombo.getItems().addAll(AmbienteFiscal.values());
        ufCombo.getItems().addAll(UnidadeFederativa.values());
        carregarEmitente();
    }

    // ------------------------------------------------------------- Excel

    /**
     * Exporta tudo para .xlsx.
     *
     * <p>A planilha é montada em memória e só então gravada: se a geração
     * falhar no meio, o cliente não fica com um arquivo pela metade que abre e
     * parece completo.
     */
    @FXML
    void onExportarExcel() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Exportar dados para Excel");
        chooser.setInitialFileName("dados-loja-"
                + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) + ".xlsx");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Planilha do Excel", "*.xlsx"));
        File destino = chooser.showSaveDialog(
                btnExportarExcel.getScene() != null ? btnExportarExcel.getScene().getWindow() : null);
        if (destino == null) {
            return;
        }

        btnExportarExcel.setDisable(true);
        exportProgress.setVisible(true);
        exportProgress.setManaged(true);
        exportStatusLabel.setText("Gerando planilha…");

        Task<Long> task = new Task<>() {
            @Override
            protected Long call() throws Exception {
                byte[] planilha = UiContext.get().relatorioService().exportarDadosXlsx();
                Files.write(destino.toPath(), planilha);
                return (long) planilha.length;
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            finalizarExportUi();
            exportStatusLabel.setText(String.format(
                    "✓ Planilha salva: %s (%.0f KB)", destino.getName(), task.getValue() / 1024.0));
            abrirArquivo(destino);
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            finalizarExportUi();
            Throwable erro = task.getException();
            log.warn("Falha ao exportar dados para Excel", erro);
            exportStatusLabel.setText(
                    erro instanceof IllegalStateException && erro.getMessage() != null
                            ? erro.getMessage()
                            : "Não foi possível gerar a planilha. Tente novamente.");
        }));
        Thread.startVirtualThread(task);
    }

    private void finalizarExportUi() {
        btnExportarExcel.setDisable(false);
        exportProgress.setVisible(false);
        exportProgress.setManaged(false);
    }

    private void abrirArquivo(File arquivo) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(arquivo);
            }
        } catch (Exception e) {
            log.warn("Não foi possível abrir o arquivo automaticamente: {}", e.getMessage());
        }
    }

    // ------------------------------------------------------------- Fiscal

    private void carregarEmitente() {
        Emitente emitente;
        try {
            emitente = UiContext.get().emitenteService().carregar();
        } catch (RuntimeException ex) {
            log.warn("Não foi possível carregar os dados fiscais", ex);
            fiscalResumoLabel.setText("Não foi possível carregar os dados fiscais.");
            return;
        }
        cnpjField.setText(emitente.cnpj());
        razaoSocialField.setText(emitente.razaoSocial());
        nomeFantasiaField.setText(emitente.nomeFantasia().orElse(""));
        inscricaoEstadualField.setText(emitente.inscricaoEstadual());
        regimeCombo.setValue(emitente.regime());
        ambienteCombo.setValue(emitente.ambiente());
        serieField.setText(emitente.serieNfce());

        Emitente.Endereco endereco = emitente.endereco();
        logradouroField.setText(endereco.logradouro());
        numeroField.setText(endereco.numero());
        complementoField.setText(endereco.complemento().orElse(""));
        bairroField.setText(endereco.bairro());
        municipioField.setText(endereco.municipio());
        codigoIbgeField.setText(endereco.codigoMunicipioIbge());
        ufCombo.setValue(UnidadeFederativa.porSigla(endereco.uf()).orElse(null));
        cepField.setText(endereco.cep());

        mostrarSituacao(emitente);
    }

    /**
     * Estado da configuração em uma frase, mais a lista do que falta.
     *
     * <p>O aviso sobre produção é destacado de propósito: a partir do momento em
     * que o ambiente muda, cada venda concluída passa a gerar documento fiscal
     * com efeito jurídico. É a única alteração desta tela que não se desfaz.
     */
    private void mostrarSituacao(Emitente emitente) {
        List<String> pendencias = emitente.pendencias();
        if (pendencias.isEmpty()) {
            fiscalResumoLabel.setText(emitente.ambiente().ehProducao()
                    ? "Configurado — ambiente de PRODUÇÃO. As notas emitidas têm valor fiscal."
                    : "Configurado — ambiente de homologação. As notas não têm valor fiscal.");
            fiscalPendenciasLabel.setText("");
            fiscalPendenciasLabel.setManaged(false);
            fiscalPendenciasLabel.setVisible(false);
            return;
        }
        fiscalResumoLabel.setText("Emissão fiscal ainda não configurada.");
        fiscalPendenciasLabel.setText("Faltam: " + String.join(", ", pendencias) + ".");
        fiscalPendenciasLabel.setManaged(true);
        fiscalPendenciasLabel.setVisible(true);
    }

    @FXML
    void onSalvarFiscal() {
        fiscalStatusLabel.setText("");
        Emitente emitente = lerEmitenteDoFormulario();

        btnSalvarFiscal.setDisable(true);
        Task<Emitente> task = new Task<>() {
            @Override
            protected Emitente call() {
                return UiContext.get().emitenteService().salvar(emitente);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            btnSalvarFiscal.setDisable(false);
            Emitente salvo = task.getValue();
            fiscalStatusLabel.setText("✓ Dados fiscais salvos.");
            mostrarSituacao(salvo);
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            btnSalvarFiscal.setDisable(false);
            Throwable erro = task.getException();
            log.warn("Falha ao salvar dados fiscais", erro);
            // Mensagem de regra de negócio é escrita para o operador e pode ser
            // exibida; qualquer outra falha vira texto genérico e o detalhe
            // fica no log.
            fiscalStatusLabel.setText(
                    erro instanceof IllegalArgumentException && erro.getMessage() != null
                            ? erro.getMessage()
                            : "Não foi possível salvar os dados fiscais. Tente novamente.");
        }));
        Thread.startVirtualThread(task);
    }

    private Emitente lerEmitenteDoFormulario() {
        return new Emitente(
                cnpjField.getText(),
                razaoSocialField.getText(),
                textoOpcional(nomeFantasiaField.getText()),
                inscricaoEstadualField.getText(),
                regimeCombo.getValue(),
                ambienteCombo.getValue(),
                serieField.getText(),
                new Emitente.Endereco(
                        logradouroField.getText(),
                        numeroField.getText(),
                        textoOpcional(complementoField.getText()),
                        bairroField.getText(),
                        municipioField.getText(),
                        codigoIbgeField.getText(),
                        ufCombo.getValue() == null ? "" : ufCombo.getValue().name(),
                        cepField.getText())
        );
    }

    private static Optional<String> textoOpcional(String valor) {
        return valor == null || valor.isBlank() ? Optional.empty() : Optional.of(valor.trim());
    }

    @FXML
    void onExecutarBackup() {
        var session = UiContext.get().sessionManager().current().orElse(null);
        if (session == null) {
            backupStatusLabel.setText("Sessão expirada. Entre novamente para executar o backup.");
            return;
        }
        btnExecutarBackup.setDisable(true);
        mostrarProgresso(true);
        backupStatusLabel.setText("Executando backup…");

        Task<BackupService.ResultadoBackup> task = new Task<>() {
            @Override
            protected BackupService.ResultadoBackup call() {
                return UiContext.get().backupService().executarBackupManual(session);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            BackupService.ResultadoBackup r = task.getValue();
            backupStatusLabel.setText("✓ Backup concluído: " + r.arquivo().getFileName());
            atualizarUltimoBackup(r.arquivo().getParent());
            finalizarBackupUi();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable err = task.getException();
            log.warn("Falha no backup manual", err);
            backupStatusLabel.setText(err != null && err.getMessage() != null
                    ? "Não foi possível concluir o backup: " + err.getMessage()
                    : "Não foi possível concluir o backup. Tente novamente.");
            finalizarBackupUi();
        }));
        new Thread(task, "backup-manual").start();
    }

    @Override
    public void refresh() {
        atualizarUltimoBackup(UiContext.get().backupService().resolverDiretorioBackup());
        carregarEmitente();
    }

    private void finalizarBackupUi() {
        btnExecutarBackup.setDisable(false);
        mostrarProgresso(false);
    }

    private void mostrarProgresso(boolean visivel) {
        backupProgress.setVisible(visivel);
        backupProgress.setManaged(visivel);
    }

    private void atualizarUltimoBackup(Path dir) {
        var arquivos = UiContext.get().backupService().listarArquivos(dir);
        ultimoBackupLabel.setText(arquivos.isEmpty()
                ? "Nenhum backup executado até agora"
                : arquivos.getFirst().getFileName().toString());
    }
}
