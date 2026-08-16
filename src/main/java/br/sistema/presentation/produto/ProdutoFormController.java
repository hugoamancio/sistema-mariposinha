package br.sistema.presentation.produto;

import br.sistema.application.auth.AccessDeniedException;
import br.sistema.application.service.ProdutoService;
import br.sistema.domain.model.fiscal.DadosFiscaisProduto;
import br.sistema.domain.model.fiscal.OrigemMercadoria;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppLabel;
import br.sistema.presentation.component.AppTextField;
import br.sistema.presentation.component.MoedaTextFormatter;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.function.BooleanSupplier;

public class ProdutoFormController {

    @FXML
    private AppTextField nomeField;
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
    private AppTextField precoVendaField;
    @FXML
    private AppTextField precoCustoField;
    @FXML
    private AppTextField garantiaDiasField;
    @FXML
    private ComboBox<StatusProduto> statusCombo;
    @FXML
    private AppTextField identificadorEtiquetaField;
    @FXML
    private TextArea descricaoArea;
    @FXML
    private AppLabel fiscalAjudaLabel;
    @FXML
    private AppTextField ncmField;
    @FXML
    private AppTextField cfopField;
    @FXML
    private AppTextField cstIcmsField;
    @FXML
    private AppTextField unidadeComercialField;
    @FXML
    private ComboBox<OrigemMercadoria> origemCombo;
    @FXML
    private AppTextField cestField;
    @FXML
    private AppTextField gtinField;
    @FXML
    private AppTextField cstPisField;
    @FXML
    private AppTextField cstCofinsField;
    @FXML
    private AppLabel fiscalPendenciaLabel;
    @FXML
    private AppLabel errorLabel;
    @FXML
    private AppButton btnSalvar;
    @FXML
    private AppButton btnCancelar;

    private Long editId;
    /** Código do produto em edição (preservado); em produtos novos é gerado no serviço. */
    private String codigoExistente = "";
    /**
     * Imagem já gravada no produto em edição.
     *
     * <p>O cadastro não oferece mais escolher imagem, mas produtos antigos podem
     * ter uma. Reescrevê-los com vazio apagaria esse dado sem que ninguém tenha
     * pedido — remover o campo da tela não é o mesmo que apagar o conteúdo.
     */
    private Optional<String> imagemExistente = Optional.empty();
    private Runnable onSaved = () -> {};
    private BooleanSupplier onCancel = () -> false;

    @FXML
    void initialize() {
        statusCombo.getItems().addAll(StatusProduto.values());
        origemCombo.getItems().addAll(OrigemMercadoria.values());
        origemCombo.setValue(OrigemMercadoria.NACIONAL);

        // Preço com máscara de centavos: o operador digita só dígitos e a
        // vírgula já está no lugar. Evita o erro clássico de digitar "50"
        // pretendendo cinquenta reais e gravar cinquenta centavos.
        precoVendaField.setTextFormatter(MoedaTextFormatter.criar());
        precoVendaField.setText(MoedaTextFormatter.zero());
        // Custo com a mesma máscara; 0,00 = "não informado" (fora do CMV).
        precoCustoField.setTextFormatter(MoedaTextFormatter.criar());
        precoCustoField.setText(MoedaTextFormatter.zero());
        // Garantia aceita só dígitos — campo de dias, não de texto.
        garantiaDiasField.setTextFormatter(new javafx.scene.control.TextFormatter<String>(mudanca ->
                mudanca.getControlNewText().matches("\\d{0,4}") ? mudanca : null));

        btnSalvar.setOnAction(e -> salvar());
        btnCancelar.setOnAction(e -> onCancel.getAsBoolean());
        if (!btnSalvar.getStyleClass().contains("app-button-primary")) {
            btnSalvar.getStyleClass().add("app-button-primary");
        }

        // O aviso do que falta acompanha a digitação: descobrir só ao salvar
        // que faltava o CFOP obriga a reabrir o formulário.
        for (AppTextField campo : new AppTextField[]{ncmField, cfopField, cstIcmsField}) {
            campo.textProperty().addListener((obs, antigo, novo) -> atualizarPendenciaFiscal());
        }
        atualizarPendenciaFiscal();
    }

    /**
     * Mostra se o produto está apto a compor nota fiscal. Não bloqueia o salvar:
     * o cadastro comercial é válido sem classificação fiscal, e forçar o
     * contrário impediria de cadastrar produto para vender enquanto os dados
     * fiscais não chegam do contador.
     */
    private void atualizarPendenciaFiscal() {
        DadosFiscaisProduto fiscais = lerDadosFiscais();
        if (fiscais.completoParaEmissao()) {
            fiscalPendenciaLabel.setText("✓ Produto apto a compor nota fiscal.");
            return;
        }
        String faltando = fiscais.descreverPendencias();
        fiscalPendenciaLabel.setText(
                "Sem " + faltando + ", este produto pode ser vendido, mas não entra em nota fiscal.");
    }

    private DadosFiscaisProduto lerDadosFiscais() {
        return new DadosFiscaisProduto(
                optionalText(ncmField.getText()),
                optionalText(cestField.getText()),
                optionalText(cfopField.getText()),
                optionalText(unidadeComercialField.getText()),
                origemCombo.getValue() == null ? OrigemMercadoria.NACIONAL : origemCombo.getValue(),
                optionalText(cstIcmsField.getText()),
                optionalText(cstPisField.getText()),
                optionalText(cstCofinsField.getText()),
                optionalText(gtinField.getText())
        );
    }

    public void prepararNovo(Runnable onSaved, BooleanSupplier onCancel) {
        this.editId = null;
        this.codigoExistente = "";
        this.imagemExistente = Optional.empty();
        this.onSaved = onSaved;
        this.onCancel = onCancel;
        statusCombo.setVisible(false);
        statusCombo.setManaged(false);
        quantidadeField.setText("0");
        precoVendaField.setText(MoedaTextFormatter.zero());
        precoCustoField.setText(MoedaTextFormatter.zero());
        garantiaDiasField.setText("");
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
        codigoExistente = produto.codigo();
        imagemExistente = produto.imagemPath();
        nomeField.setText(produto.nome());
        codigoBarrasField.setText(produto.codigoBarras().orElse(""));
        categoriaField.setText(produto.categoria().orElse(""));
        marcaField.setText(produto.marca().orElse(""));
        corField.setText(produto.cor().orElse(""));
        tamanhoField.setText(produto.tamanho().orElse(""));
        quantidadeField.setText(String.valueOf(produto.quantidade()));
        precoVendaField.setText(MoedaTextFormatter.formatar(produto.precoVenda()));
        precoCustoField.setText(MoedaTextFormatter.formatar(produto.precoCusto()));
        garantiaDiasField.setText(produto.garantiaDias().map(String::valueOf).orElse(""));
        statusCombo.setValue(produto.status());
        identificadorEtiquetaField.setText(produto.identificadorEtiqueta().orElse(""));
        descricaoArea.setText(produto.descricao().orElse(""));

        DadosFiscaisProduto fiscais = produto.dadosFiscais();
        ncmField.setText(fiscais.ncm().orElse(""));
        cestField.setText(fiscais.cest().orElse(""));
        cfopField.setText(fiscais.cfop().orElse(""));
        unidadeComercialField.setText(fiscais.unidadeComercial().orElse(""));
        origemCombo.setValue(fiscais.origem());
        cstIcmsField.setText(fiscais.cstIcms().orElse(""));
        cstPisField.setText(fiscais.cstPis().orElse(""));
        cstCofinsField.setText(fiscais.cstCofins().orElse(""));
        gtinField.setText(fiscais.gtin().orElse(""));
        atualizarPendenciaFiscal();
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
        // A máscara garante o formato; o que ainda falta garantir é que alguém
        // de fato informou um preço. Zero passaria por todas as validações do
        // serviço (que aceita >= 0) e viraria produto vendido de graça no PDV.
        BigDecimal venda = MoedaTextFormatter.valorDe(precoVendaField.getText());
        if (venda.signum() <= 0) {
            throw new IllegalArgumentException("Informe o preço de venda do produto");
        }
        // Código do produto: gerado automaticamente no serviço para produtos novos
        // (campo vazio); em edição, preserva o código existente.
        String codigo = editId == null ? "" : codigoExistente;
        StatusProduto status = editId == null ? StatusProduto.ATIVO : statusCombo.getValue();
        return new ProdutoService.ProdutoCadastro(
                nomeField.getText(),
                codigo,
                optionalText(codigoBarrasField.getText()),
                optionalText(categoriaField.getText()),
                optionalText(marcaField.getText()),
                optionalText(corField.getText()),
                optionalText(tamanhoField.getText()),
                quantidade,
                MoedaTextFormatter.valorDe(precoCustoField.getText()),
                venda,
                Optional.empty(),
                optionalText(descricaoArea.getText()),
                status,
                // Imagem saiu do cadastro: produto novo nasce sem, produto
                // existente mantém a que já tinha.
                imagemExistente,
                optionalText(identificadorEtiquetaField.getText()),
                lerDadosFiscais(),
                lerGarantiaDias()
        );
    }

    private Optional<Integer> lerGarantiaDias() {
        String texto = garantiaDiasField.getText();
        if (texto == null || texto.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(Integer.parseInt(texto.trim()));
    }

    private static Optional<String> optionalText(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(value.trim());
    }
}
