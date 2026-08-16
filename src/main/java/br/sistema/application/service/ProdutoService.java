package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.domain.model.devolucao.GarantiaRegras;
import br.sistema.domain.model.fiscal.DadosFiscaisProduto;
import br.sistema.domain.model.fiscal.FiscalRegras;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.ProdutoRegras;
import br.sistema.domain.model.produto.StatusProduto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class ProdutoService {

    private final ProdutoRepository produtoRepository;
    private final AuthorizationService authorizationService;
    private final AuditoriaService auditoriaService;
    private final SessionManager sessionManager;
    private EstoqueService estoqueService;

    public ProdutoService(
            ProdutoRepository produtoRepository,
            AuthorizationService authorizationService,
            AuditoriaService auditoriaService,
            SessionManager sessionManager
    ) {
        this.produtoRepository = produtoRepository;
        this.authorizationService = authorizationService;
        this.auditoriaService = auditoriaService;
        this.sessionManager = sessionManager;
    }

    public void setEstoqueService(EstoqueService estoqueService) {
        this.estoqueService = estoqueService;
    }

    public Produto criar(ProdutoCadastro dados) {
        authorizationService.require(Permissao.GERENCIAR_PRODUTOS);
        validarCadastro(dados);
        String codigo = (dados.codigo() == null || dados.codigo().isBlank())
                ? gerarCodigoUnico()
                : ProdutoRegras.normalizeCodigo(dados.codigo());
        if (produtoRepository.existsByCodigo(codigo, null)) {
            throw new IllegalArgumentException("Já existe produto com o código: " + codigo);
        }
        validarCodigoBarrasDuplicado(dados.codigoBarras(), null);
        Instant now = Instant.now();
        Produto produto = montarProduto(null, dados, codigo, StatusProduto.ATIVO, now, now);
        Produto saved = produtoRepository.save(produto);
        if (estoqueService != null) {
            estoqueService.inicializarEstoque(saved.id(), saved.quantidade(), 0);
        }
        sessionManager.current().ifPresent(session ->
                auditoriaService.registrarProdutoCriado(session, saved.id(), saved.codigo()));
        return saved;
    }

    public Produto atualizar(long id, ProdutoCadastro dados) {
        authorizationService.require(Permissao.GERENCIAR_PRODUTOS);
        Produto existing = findByIdOrThrow(id);
        validarCadastro(dados);
        String codigo = ProdutoRegras.normalizeCodigo(dados.codigo());
        if (produtoRepository.existsByCodigo(codigo, id)) {
            throw new IllegalArgumentException("Já existe produto com o código: " + codigo);
        }
        validarCodigoBarrasDuplicado(dados.codigoBarras(), id);
        StatusProduto status = dados.status() != null ? dados.status() : existing.status();
        Instant now = Instant.now();
        int quantidade = existing.quantidade();
        if (dados.quantidade() != existing.quantidade()) {
            if (estoqueService != null) {
                estoqueService.registrarAjuste(id, dados.quantidade() - existing.quantidade(),
                        "Ajuste via cadastro produto");
                quantidade = dados.quantidade();
            } else {
                quantidade = dados.quantidade();
            }
        }
        ProdutoCadastro dadosComQty = new ProdutoCadastro(
                dados.nome(),
                dados.codigo(),
                dados.codigoBarras(),
                dados.categoria(),
                dados.marca(),
                dados.cor(),
                dados.tamanho(),
                quantidade,
                dados.precoCusto(),
                dados.precoVenda(),
                dados.margemLucro(),
                dados.descricao(),
                status,
                dados.imagemPath(),
                dados.identificadorEtiqueta(),
                dados.dadosFiscais(),
                dados.garantiaDias()
        );

        Produto updated = montarProduto(id, dadosComQty, codigo, status, existing.criadoEm(), now);
        Produto saved = produtoRepository.save(updated);
        sessionManager.current().ifPresent(session ->
                auditoriaService.registrarProdutoAtualizado(session, saved.id(), "codigo=" + saved.codigo()));
        return saved;
    }

    public void inativar(long id) {
        authorizationService.require(Permissao.GERENCIAR_PRODUTOS);
        Produto existing = findByIdOrThrow(id);
        if (existing.status() == StatusProduto.INATIVO) {
            throw new IllegalArgumentException("Produto já está inativo");
        }
        Instant now = Instant.now();
        Produto inativo = new Produto(
                existing.id(),
                existing.nome(),
                existing.codigo(),
                existing.codigoBarras(),
                existing.categoria(),
                existing.marca(),
                existing.cor(),
                existing.tamanho(),
                existing.quantidade(),
                existing.precoCusto(),
                existing.precoVenda(),
                existing.margemLucro(),
                existing.descricao(),
                StatusProduto.INATIVO,
                existing.imagemPath(),
                existing.identificadorEtiqueta(),
                existing.criadoEm(),
                now,
                // Inativar é mudança de status, não de cadastro: sem repassar a
                // classificação fiscal e a garantia, a forma reduzida do
                // construtor as substituiria por vazias.
                existing.dadosFiscais(),
                existing.garantiaDias()
        );
        produtoRepository.save(inativo);
        sessionManager.current().ifPresent(session ->
                auditoriaService.registrarProdutoInativado(session, id, existing.codigo()));
    }

    public Produto buscarPorId(long id) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        return findByIdOrThrow(id);
    }

    public Optional<Produto> buscarPorCodigo(String codigo) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        if (codigo == null || codigo.isBlank()) {
            return Optional.empty();
        }
        return produtoRepository.findByCodigo(ProdutoRegras.normalizeCodigo(codigo));
    }

    public List<Produto> listar(String termoBusca) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        if (termoBusca == null || termoBusca.isBlank()) {
            return produtoRepository.findAllOrdenadosPorNome();
        }
        return produtoRepository.pesquisar(termoBusca);
    }

    public boolean ehVendavel(long id) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        return ProdutoRegras.ehVendavel(findByIdOrThrow(id));
    }

    /** Gera um código de produto único no formato aceito por {@code ProdutoRegras} (ex.: "PMK3F9A2"). */
    private String gerarCodigoUnico() {
        for (int tentativa = 0; tentativa < 30; tentativa++) {
            String candidato = "P" + Long.toString(System.nanoTime(), 36).toUpperCase(java.util.Locale.ROOT);
            if (candidato.length() > 50) {
                candidato = candidato.substring(0, 50);
            }
            if (!produtoRepository.existsByCodigo(candidato, null)) {
                return candidato;
            }
        }
        throw new IllegalStateException("Não foi possível gerar um código único para o produto");
    }

    private void validarCadastro(ProdutoCadastro dados) {
        if (dados.nome() == null || dados.nome().isBlank()) {
            throw new IllegalArgumentException("Nome é obrigatório");
        }
        // Código em branco é permitido: será gerado automaticamente (ver criar()).
        if (dados.codigo() != null && !dados.codigo().isBlank()) {
            ProdutoRegras.validarFormatoCodigo(dados.codigo());
        }
        ProdutoRegras.validarCodigoBarras(dados.codigoBarras());
        ProdutoRegras.validarPrecoCusto(dados.precoCusto() != null ? dados.precoCusto() : BigDecimal.ZERO);
        if (dados.precoVenda() == null || dados.precoVenda().signum() < 0) {
            throw new IllegalArgumentException("Preço de venda deve ser maior ou igual a zero");
        }
        if (dados.quantidade() < 0) {
            throw new IllegalArgumentException("Quantidade deve ser maior ou igual a zero");
        }
        validarDadosFiscais(dados.dadosFiscais());
        dados.garantiaDias().ifPresent(GarantiaRegras::validarPrazo);
    }

    /**
     * Confere o <b>formato</b> dos campos fiscais preenchidos. Campo em branco
     * passa: a classificação fiscal é opcional no cadastro e só é cobrada na
     * emissão da nota. O que não passa é um NCM de 7 dígitos ou um CFOP com
     * letra — erro de digitação que, sem esta checagem, só apareceria como
     * rejeição da SEFAZ no meio de uma venda.
     */
    private void validarDadosFiscais(DadosFiscaisProduto fiscais) {
        if (fiscais == null) {
            return;
        }
        fiscais.ncm().ifPresent(FiscalRegras::validarNcm);
        fiscais.cfop().ifPresent(FiscalRegras::validarCfop);
        fiscais.cest().ifPresent(cest -> {
            if (!FiscalRegras.cestValido(cest)) {
                throw new IllegalArgumentException("CEST deve ter 7 dígitos");
            }
        });
        fiscais.gtin().ifPresent(gtin -> {
            if (!FiscalRegras.gtinValido(gtin)) {
                throw new IllegalArgumentException(
                        "GTIN inválido. Deixe em branco se o produto não tem código de barras de fabricante");
            }
        });
    }

    private void validarCodigoBarrasDuplicado(Optional<String> codigoBarras, Long excluirId) {
        if (codigoBarras == null || codigoBarras.isEmpty()) {
            return;
        }
        String value = codigoBarras.get().trim();
        if (value.isBlank()) {
            return;
        }
        if (produtoRepository.existsByCodigoBarras(value, excluirId)) {
            throw new IllegalArgumentException("Já existe produto com o código de barras informado");
        }
    }

    private Produto montarProduto(
            Long id,
            ProdutoCadastro dados,
            String codigo,
            StatusProduto status,
            Instant criadoEm,
            Instant atualizadoEm
    ) {
        BigDecimal custo = dados.precoCusto() != null ? dados.precoCusto() : BigDecimal.ZERO;
        // Custo zero significa "não informado" (convenção da V6): nesse caso a
        // margem fica vazia em vez de fingir 100% de lucro.
        Optional<BigDecimal> margem = dados.margemLucro().isPresent()
                ? dados.margemLucro()
                : (custo.signum() > 0
                        ? Optional.of(ProdutoRegras.calcularMargemLucro(custo, dados.precoVenda()))
                        : Optional.empty());
        return new Produto(
                id,
                dados.nome().trim(),
                codigo,
                emptyToOptional(dados.codigoBarras()),
                emptyToOptional(dados.categoria()),
                emptyToOptional(dados.marca()),
                emptyToOptional(dados.cor()),
                emptyToOptional(dados.tamanho()),
                dados.quantidade(),
                custo,
                dados.precoVenda(),
                margem,
                emptyToOptional(dados.descricao()),
                status,
                dados.imagemPath(),
                emptyToOptional(dados.identificadorEtiqueta()),
                criadoEm,
                atualizadoEm,
                dados.dadosFiscais(),
                dados.garantiaDias()
        );
    }

    private static Optional<String> emptyToOptional(Optional<String> value) {
        if (value == null || value.isEmpty()) {
            return Optional.empty();
        }
        String trimmed = value.get().trim();
        return trimmed.isEmpty() ? Optional.empty() : Optional.of(trimmed);
    }

    private Produto findByIdOrThrow(long id) {
        return produtoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado: " + id));
    }

    public record ProdutoCadastro(
            String nome,
            String codigo,
            Optional<String> codigoBarras,
            Optional<String> categoria,
            Optional<String> marca,
            Optional<String> cor,
            Optional<String> tamanho,
            int quantidade,
            BigDecimal precoCusto,
            BigDecimal precoVenda,
            Optional<BigDecimal> margemLucro,
            Optional<String> descricao,
            StatusProduto status,
            Optional<String> imagemPath,
            Optional<String> identificadorEtiqueta,
            DadosFiscaisProduto dadosFiscais,
            Optional<Integer> garantiaDias
    ) {

        public ProdutoCadastro {
            dadosFiscais = dadosFiscais == null ? DadosFiscaisProduto.vazio() : dadosFiscais;
            garantiaDias = garantiaDias == null ? Optional.empty() : garantiaDias;
        }

        /** Forma com dados fiscais mas sem garantia (chamadas anteriores à V6). */
        public ProdutoCadastro(
                String nome,
                String codigo,
                Optional<String> codigoBarras,
                Optional<String> categoria,
                Optional<String> marca,
                Optional<String> cor,
                Optional<String> tamanho,
                int quantidade,
                java.math.BigDecimal precoCusto,
                java.math.BigDecimal precoVenda,
                Optional<java.math.BigDecimal> margemLucro,
                Optional<String> descricao,
                StatusProduto status,
                Optional<String> imagemPath,
                Optional<String> identificadorEtiqueta,
                DadosFiscaisProduto dadosFiscais
        ) {
            this(nome, codigo, codigoBarras, categoria, marca, cor, tamanho, quantidade,
                    precoCusto, precoVenda, margemLucro, descricao, status, imagemPath,
                    identificadorEtiqueta, dadosFiscais, Optional.empty());
        }

        /** Forma sem classificação fiscal — cadastro puramente comercial. */
        public ProdutoCadastro(
                String nome,
                String codigo,
                Optional<String> codigoBarras,
                Optional<String> categoria,
                Optional<String> marca,
                Optional<String> cor,
                Optional<String> tamanho,
                int quantidade,
                BigDecimal precoCusto,
                BigDecimal precoVenda,
                Optional<BigDecimal> margemLucro,
                Optional<String> descricao,
                StatusProduto status,
                Optional<String> imagemPath,
                Optional<String> identificadorEtiqueta
        ) {
            this(nome, codigo, codigoBarras, categoria, marca, cor, tamanho, quantidade,
                    precoCusto, precoVenda, margemLucro, descricao, status, imagemPath,
                    identificadorEtiqueta, DadosFiscaisProduto.vazio(), Optional.empty());
        }
    }
}
