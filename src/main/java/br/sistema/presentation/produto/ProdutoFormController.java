package br.sistema.presentation.produto;

import br.sistema.application.auth.AccessDeniedException;
import br.sistema.application.service.ProdutoService;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.ProdutoRegras;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppLabel;
import br.sistema.presentation.component.AppTextField;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.BooleanSupplier;

public class ProdutoFormController {

    @FXML
    private AppTextField nomeField;
    @FXML
    private AppTextField codigoField;
    @FXML
    private AppTextField codigoBarrasField;
    @FXML
    private AppTextField categoriaField;
    @FXML
    private AppTextField marcaField;
    @FXML
    private AppTextField corField;
    @FXML
    private AppTextField tamanhoField;
    @FXML
    private AppTextField quantidadeField;
    @FXML
    private AppTextField precoCustoField;
    @FXML
    private AppTextField precoVendaField;
    @FXML
    private Label margemLabel;
    @FXML
    private ComboBox<StatusProduto> statusCombo;
    @FXML
    private AppTextField identificadorEtiquetaField;
    @FXML
    private TextArea descricaoArea;
    @FXML
    private AppLabel imagemPathLabel;
    @FXML
    private AppButton btnEscolherImagem;
    @FXML
    private AppLabel errorLabel;
    @FXML
    private AppButton btnSalvar;
    @FXML
    private AppButton btnCancelar;

    private Long editId;
    private Optional<String> imagemPath = Optional.empty();
    private Runnable onSaved = () -> {};
    private BooleanSupplier onCancel = () -> false;

    @FXML
    void initialize() {
        statusCombo.getItems().addAll(StatusProduto.values());
        Runnable updateMargem = this::updateMargemPreview;
        precoCustoField.focusedProperty().addListener((o, old, focused) -> {
            if (!focused) {
                updateMargem.run();
            }
        });
        precoVendaField.focusedProperty().addListener((o, old, focused) -> {
            if (!focused) {
                updateMargem.run();
            }
        });
        btnEscolherImagem.setOnAction(e -> escolherImagem());
        btnSalvar.setOnAction(e -> salvar());
        btnCancelar.setOnAction(e -> onCancel.getAsBoolean());
        if (!btnSalvar.getStyleClass().contains("app-button-primary")) {
            btnSalvar.getStyleClass().add("app-button-primary");
        }
    }

    public void prepararNovo(Runnable onSaved, BooleanSupplier onCancel) {
        this.editId = null;
        this.onSaved = onSaved;
        this.onCancel = onCancel;
        statusCombo.setVisible(false);
        statusCombo.setManaged(false);
        quantidadeField.setText("0");
        precoCustoField.setText("0");
        precoVendaField.setText("0");
        updateMargemPreview();
    }

    public void prepararEdicao(Produto produto, Runnable onSaved, BooleanSupplier onCancel) {
        this.editId = produto.id();
        this.onSaved = onSaved;
        this.onCancel = onCancel;
        statusCombo.setVisible(true);
        statusCombo.setManaged(true);
        loadFromDomain(produto);
    }

    private void loadFromDomain(Produto produto) {
        nomeField.setText(produto.nome());
        codigoField.setText(produto.codigo());
        codigoBarrasField.setText(produto.codigoBarras().orElse(""));
        categoriaField.setText(produto.categoria().orElse(""));
        marcaField.setText(produto.marca().orElse(""));
        corField.setText(produto.cor().orElse(""));
        tamanhoField.setText(produto.tamanho().orElse(""));
        quantidadeField.setText(String.valueOf(produto.quantidade()));
        precoCustoField.setText(produto.precoCusto().toPlainString());
        precoVendaField.setText(produto.precoVenda().toPlainString());
        statusCombo.setValue(produto.status());
        identificadorEtiquetaField.setText(produto.identificadorEtiqueta().orElse(""));
        descricaoArea.setText(produto.descricao().orElse(""));
        imagemPath = produto.imagemPath();
        imagemPathLabel.setText(imagemPath.orElse("Nenhuma"));
        updateMargemPreview();
    }

    private void updateMargemPreview() {
        try {
            BigDecimal custo = parseDecimal(precoCustoField.getText(), "Preço de custo inválido");
            BigDecimal venda = parseDecimal(precoVendaField.getText(), "Preço de venda inválido");
            margemLabel.setText(ProdutoRegras.calcularMargemLucro(custo, venda).toPlainString() + "%");
        } catch (IllegalArgumentException e) {
            margemLabel.setText("-");
        }
    }

    private void salvar() {
        errorLabel.setText("");
        try {
            ProdutoService.ProdutoCadastro cadastro = buildCadastro();
            btnSalvar.setDisable(true);
            Task<Produto> task = new Task<>() {
                @Override
                protected Produto call() {
                    ProdutoService service = UiContext.get().produtoService();
                    if (editId == null) {
                        return service.criar(cadastro);
                    }
                    return service.atualizar(editId, cadastro);
                }
            };
            task.setOnSucceeded(e -> Platform.runLater(() -> {
                btnSalvar.setDisable(false);
                onSaved.run();
            }));
            task.setOnFailed(e -> Platform.runLater(() -> {
                btnSalvar.setDisable(false);
                Throwable ex = task.getException();
                if (ex instanceof IllegalArgumentException || ex instanceof AccessDeniedException) {
                    errorLabel.setText(ex.getMessage());
                } else {
                    errorLabel.setText("Não foi possível salvar o produto");
                }
            }));
            Thread.startVirtualThread(task);
        } catch (IllegalArgumentException ex) {
            errorLabel.setText(ex.getMessage());
        }
    }

    ProdutoService.ProdutoCadastro buildCadastro() {
        int quantidade = Integer.parseInt(quantidadeField.getText().trim());
        if (quantidade < 0) {
            throw new IllegalArgumentException("Quantidade deve ser maior ou igual a zero");
        }
        BigDecimal custo = parseDecimal(precoCustoField.getText(), "Preço de custo inválido");
        BigDecimal venda = parseDecimal(precoVendaField.getText(), "Preço de venda inválido");
        StatusProduto status = editId == null ? StatusProduto.ATIVO : statusCombo.getValue();
        return new ProdutoService.ProdutoCadastro(
                nomeField.getText(),
                codigoField.getText(),
                optionalText(codigoBarrasField.getText()),
                optionalText(categoriaField.getText()),
                optionalText(marcaField.getText()),
                optionalText(corField.getText()),
                optionalText(tamanhoField.getText()),
                quantidade,
                custo,
                venda,
                Optional.empty(),
                optionalText(descricaoArea.getText()),
                status,
                imagemPath,
                optionalText(identificadorEtiquetaField.getText())
        );
    }

    private void escolherImagem() {
        Window window = nomeField.getScene().getWindow();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Imagem do produto");
        var file = chooser.showOpenDialog(window);
        if (file == null) {
            return;
        }
        try {
            Path dir = Path.of(System.getProperty("user.home"), ".sistema", "imagens");
            Files.createDirectories(dir);
            String filename = System.nanoTime() + "_" + file.getName();
            Path target = dir.resolve(filename);
            Files.copy(file.toPath(), target);
            imagemPath = Optional.of(target.toString());
            imagemPathLabel.setText(target.toString());
        } catch (IOException e) {
            imagemPath = Optional.of(file.getAbsolutePath());
            imagemPathLabel.setText(file.getAbsolutePath());
        }
    }

    private static Optional<String> optionalText(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(value.trim());
    }

    private static BigDecimal parseDecimal(String text, String message) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        try {
            return new BigDecimal(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(message);
        }
    }
}
