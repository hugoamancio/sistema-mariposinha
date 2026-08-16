# HANDOFF — Contexto de continuidade (Sistem-Mariposinha)

Documento para uma IA/dev assumir o projeto com contexto completo: o que é, como
rodar, como está arquitetado, **tudo que já foi feito**, convenções que NÃO podem
ser quebradas e o que ainda falta. Leia inteiro antes de alterar código.

---

## 1. O que é o projeto

**Sistema Local de Gerenciamento de Loja** — aplicação **desktop JavaFX** (Java 21+,
FXML + CSS do JavaFX) para uma loja: PDV/Vendas, Estoque, Produtos, Etiquetas,
Notas fiscais, Dashboard, Auditoria, Usuários. Banco **local SQLite** em arquivo.

> ⚠️ **NÃO é web/React.** Toda UI é JavaFX (FXML + CSS `-fx-*`). Pedidos de "React",
> "favicon", "-apple-system" não se aplicam — adaptar os princípios para JavaFX.

- Repositório: `github.com/SocietyEducation/Sistem-Mariposinha` (branch `main`).
- Login: **admin / Admin@123** · **dev / dev** (ambos ADMINISTRADOR).

---

## 2. Ambiente e como rodar (importante)

Esta máquina de dev tem particularidades:

- **JDK 22** em `C:\Program Files\Java\jdk-22` (compila release 21; funciona).
- **Maven NÃO está no PATH** — usa-se o portátil em
  `C:\Users\ssouz\.local-tools\apache-maven-3.9.9\bin\mvn.cmd`.
- Sempre setar `JAVA_HOME` para o JDK 22 antes do Maven.
- No **PowerShell**, flags `-D` do Maven precisam de **aspas simples**:
  `'-Dmaven.test.skip=true'` (senão o PS quebra o argumento).

**Build:**
```bash
$env:JAVA_HOME="C:\Program Files\Java\jdk-22"
& "$env:USERPROFILE\.local-tools\apache-maven-3.9.9\bin\mvn.cmd" clean package '-Dmaven.test.skip=true'
```

**Rodar:**
```bash
java -jar "target\sistema-1.0-SNAPSHOT.jar" --gui
```

**Testes:** `mvn test` → devem passar **443 testes, 0 falhas** (3 pulados: integração
que exige `SISTEMA_IT_DB=true`). O banco migra sozinho no startup (`migrateOnStartup=true`).

CLIs úteis do `Bootstrap`: `--migrate`, `--check-only`, `--auth-test`, `--venda-test`,
`--dashboard-test`, `--backup-test`.

---

## 3. Arquitetura e convenções que NÃO podem ser quebradas

Arquitetura em camadas (hexagonal/onion). Regras validadas por **ArchUnit**
(`src/test/java/br/sistema/architecture/`):

- `domain` não depende de nada externo.
- `application` não depende de `infrastructure`/`presentation` (usa **ports** em
  `application/port/**`).
- **`presentation` NÃO pode depender de `infrastructure`** ← já quebramos isso uma
  vez sem querer. Geradores de PDF ficam em **`br.sistema.reports`** (pacote de
  export, fora de `infrastructure`), NÃO em `infrastructure`.
- Acesso aos serviços na UI via **`UiContext.get().xxxService()`** (fachada sobre
  `AppContext`/`ServiceRegistry`). Só `presentation.app` pode tocar `config`/`AppContext`.

**`FxmlBindingTest`**: cada campo `@FXML` de um controller PRECISA ter `fx:id`
correspondente no FXML (e a árvore precisa carregar). Ao remover/adicionar campos,
mantenha FXML e controller em sincronia, senão o teste quebra.

**Telas (shell):** navegação por `NavRoute` (enum) + `MainShellController` +
`*ViewFactory`. Para adicionar uma tela: novo valor no enum, ícone em `NavIcons`
(switch exaustivo!), botão no `main-shell.fxml`, handler `onNav*`, caso no
`selectRoute`, e uma `XxxViewFactory`.

---

## 4. Persistência (SQLite)

Migrado de PostgreSQL para **SQLite** (arquivo `data/sistema.db`, ignorado no git):

- `pom.xml`: `org.xerial:sqlite-jdbc` + `hibernate-community-dialects`
  (`SQLiteDialect`) + **Flyway 9.22.3** (o Flyway 10 removeu suporte a SQLite).
- `application.properties`: `db.jdbcUrl=jdbc:sqlite:data/sistema.db?foreign_keys=on&busy_timeout=5000&journal_mode=WAL&date_class=text`,
  `jpa.hbm2ddl=none`, `db.pool.maxSize=1`, `migrateOnStartup=true`.
- **Timestamps**: `Instant` gravado como **texto ISO-8601** (`date_class=text`);
  migrations usam `strftime('%Y-%m-%d %H:%M:%f','now')`.
- Migrations em `src/main/resources/db/migration/` (V1 schema, V2 admin, V3 backfill,
  V4 usuário dev, **V5 dados fiscais**). IDs `INTEGER PRIMARY KEY AUTOINCREMENT`;
  `GenerationType.IDENTITY`.
- **V5** adiciona colunas fiscais em `produto`, consumidor em `venda`, e **recria**
  `nota_fiscal` (SQLite não tem `DROP CONSTRAINT`) para trocar `UNIQUE(venda_id)` por
  um **índice parcial** `ux_nota_fiscal_venda_autorizada ... WHERE status='EMITIDA'`.
- **V6** cria `devolucao`/`item_devolucao` e `produto.garantia_dias`. Convenção
  importante: **`preco_custo = 0` significa "custo não informado"** — todo cálculo de
  CMV/margem exclui esses produtos em vez de tratá-los como custo zero.
- Backup: `SqliteBackupAdapter` (VACUUM INTO → ZIP), substituiu o `PgDumpLocalBackupAdapter`.

---

## 5. Design System (Apple HIG, tema claro)

Central em `src/main/resources/styles/`:
- `theme.css` — **design tokens** (looked-up colors): `-bg-canvas` #f5f5f7,
  `-bg-surface` #fff, `-text-primary` #1d1d1f, acento `-accent` #0071e3, semânticas,
  `-separator`, `-fill-*`. **Mudar cor = mexer aqui.**
- `base.css` — tipografia **Inter** (fontes embutidas em `resources/fonts/`, carregadas
  em `Theme.java`; famílias `"Inter"`, `"Inter Medium"`, `"Inter SemiBold"`) + controles.
- `components.css` — componentes: `.app-button-*`, `.app-card`, `.app-modal`
  (+ `.app-modal-wide`), `.nav-*`, `.pdv-*` (inclui `.pdv-modo-toggle`), `.app-dialog`.

Componentes reutilizáveis (`presentation/component/`): `AppButton`, `AppTextField`,
`AppTableView`, `AppModal` (overlay; tem `show(...wide)`), `AppDialogs` (Alert
estilizado via `Theme.applyToDialog`), `NavIcons` (ícones SVG inline).

Ícone do app: `resources/icons/app-icon-*.png` (sacola), setado em `SistemaApp` e no header.

Limitação JavaFX: **não há backdrop-filter (blur do fundo)**; usa-se translucidez.

---

## 6. Tudo que já foi feito (por área, com ponteiros de arquivo)

**Migração & fundação**
- PostgreSQL → SQLite (seção 4). Maven/JDK portáteis. Testes ajustados p/ SQLite.

**UI Apple HIG**
- Design system claro + Inter. Sidebar **recolhível** com ícones
  (`MainShellController.onToggleNav`, `NavIcons`). Fade nas trocas de tela.

**Vendas / PDV** (`presentation/venda/PdvController.java`, `fxml/pdv.fxml`)
- **BUG histórico corrigido**: `setBusy(true)` antes de `runServiceTask` abortava o bip.
- Campo unificado (colaborador) + fila serializada de adição (`scanQueue`).
- **Modos Leitor/Digitar** (toggle): `modoLeitor` controla captura global
  (`pdvRecebendoLeitura` retorna false em Digitar) e auto-add (`resolverOuSugerir`
  só adiciona em Leitor; em Digitar só ENTER/botão). Resolve inclusão prematura ao digitar.
- `VendaService.adicionarPorCodigo`/`localizarPorCodigo`: casa **etiqueta, código de
  barras E código interno** (`produtoPorEtiqueta` → `findByCodigoBarras` → `findByCodigo`).
- Conclusão: vai direto à tela **Venda concluída** (`VendaConcluidaController`, tem botão
  imprimir recibo). Removido `PerguntaImpressaoDialog`. Venda salva **1x** (sem duplicar).
- Recibo em PDF: `reports/ReciboPdfGenerator` (OpenPDF, formato cupom).

**Etiquetas** (`presentation/etiqueta/`, `reports/EtiquetaPdfGenerator`)
- Fluxo **Gerar PDF** + Imprimir (envia o PDF à impressora) + **Nova etiqueta**.
- Tabela/PDF mostram **só o código do PRODUTO** (não o código interno da etiqueta).
- Código da etiqueta **clicável copia** para a área de transferência.
- **Código de barras**: `ZxingCodigoBarrasAdapter` com **quiet zone (MARGIN=12)** e
  resolução 600×160; PDF em 2 colunas com espaço branco → corrige leitura de códigos
  numéricos. (Validado decodificando com ZXing.)

**Notas fiscais** (`presentation/fiscal/`, `reports/NotaFiscalPdfGenerator`)
- Botão **Gerar PDF** da nota selecionada (dados + itens da venda).
- **Fundação para emissão fiscal real (NFC-e)** — estrutura pronta, provedor ainda não
  escolhido. O que existe hoje:
  - `domain/model/fiscal/`: `Emitente` (+`Endereco`), `DadosFiscaisProduto`,
    `DestinatarioNota`, `FiscalRegras` (DV de CNPJ/CPF/GTIN/chave de acesso, formato de
    NCM/CFOP/CEST), `AmbienteFiscal`, `RegimeTributario`, `OrigemMercadoria`,
    `UnidadeFederativa` (código IBGE), `FormaPagamentoFiscal` (→ `tPag` da SEFAZ).
  - `StatusNotaFiscal` ganhou `EM_PROCESSAMENTO`, `REJEITADA`, `CONTINGENCIA`,
    `INUTILIZADA`; **rótulo e badge vivem no enum** (`rotulo()`, `estiloBadge()`) —
    não recrie switches na UI.
  - `FiscalEmissorPort` ganhou `consultar`/`cancelar`/`inutilizar` com corpo padrão
    "não disponível". `DadosEmissaoFiscal` carrega emitente, destinatário, pagamentos e
    a classificação fiscal por item. `ResultadoEmissaoFiscal` tem fábricas
    (`autorizada`/`emProcessamento`/`rejeitada`/`falhaTecnica`).
  - **Compatibilidade**: `Produto`, `NotaFiscal`, `ProdutoCadastro`, `DadosEmissaoFiscal`
    e `ResultadoEmissaoFiscal` ganharam campos novos com **construtor reduzido** que
    delega ao canônico. Por isso as ~24 chamadas antigas seguem compilando. Ao construir
    esses records, **passe os campos novos explicitamente** — a forma reduzida os zera
    (foi assim que `inativar()` quase apagou o NCM do produto).
  - `EmitenteService` grava a loja na tabela `configuracao` (que existia sem uso), via
    novo `ConfiguracaoRepository`/`JpaConfiguracaoRepository`. Leitura é tolerante
    (nunca lança, devolve `Emitente.naoConfigurado()`); escrita valida CNPJ.
  - UI: seção **Dados fiscais** em `produto-form.fxml` (avisa em tempo real o que falta)
    e card **Emissão fiscal (NFC-e)** em `configuracoes.fxml` (reaproveita a tela
    existente — não foi criada tela nova).
  - `StubFiscalEmissorAdapter` deixou de gerar chave aleatória: monta a chave com a
    estrutura oficial (cUF/AAMM/CNPJ/modelo/série/número/tpEmis/cNF + DV módulo 11).
  - **Troca de provedor = 1 linha** em `ServiceRegistry` (~L265), no mesmo padrão de
    impressão/backup.

**Auditoria** (`presentation/auditoria/`, `fxml/auditoria.fxml`)
- Backend já gravava (LOGIN, VENDA_*, PRODUTO_*, ESTOQUE_*, ETIQUETA_* etc.).
- Tela agora mostra **TOTAL DIÁRIO DE VENDAS** por intervalo De/Até
  (`DashboardService.totaisDiariosDeVendas`): por dia, nº de vendas + soma dos valores.
- **PDF do dia** (botão em cada linha) e **PDF do período** (botão no filtro), ambos em
  `reports/AuditoriaPdfGenerator`. O diário é o fechamento de caixa: indicadores,
  **quebra por forma de pagamento** (dinheiro × maquininha), venda a venda e produtos
  vendidos — vem de `DashboardService.fechamentoDoDia(LocalDate)`, que reaproveita
  consultas já existentes do `DashboardRepository` (nenhum SQL novo).

**Devoluções e trocas** (`presentation/devolucao/`, `fxml/devolucoes.fxml`, rota `DEVOLUCOES`)
- Tela própria no menu: busca a venda **pelo número do recibo**, mostra cada item com
  vendida/já devolvida/disponível + situação da garantia, spinner de quantidade,
  tipo (Devolução/Troca) e forma de reembolso (Dinheiro/PIX/Vale-troca/Troca direta).
- `DevolucaoService`: consulta (`consultarVenda`) é só leitura; `registrar` valida
  "não devolver mais que o disponível" (`DevolucaoRegras`) e o **valor é sempre
  recalculado proporcional ao PAGO** (desconto diluído) — a tela não digita valor.
- `JpaDevolucaoRepository.registrar` é transacional: devolução + estoque ENTRADA +
  movimentação + sync do produto num único commit (padrão do `JpaConcluirVendaRepository`).
- Integração: auditoria (`VENDA_DEVOLUCAO`), aba "Devoluções" no Excel, seção
  "Devoluções e trocas" + **total líquido** no PDF de fechamento do dia, e o CMV
  desconta o custo devolvido.
- **Troca por outro produto é completa** (`DevolucaoService.registrarTroca`): o
  operador adiciona os produtos novos (busca por código/etiqueta), e o sistema gera
  **devolução (crédito) + venda nova** paga com `FormaPagamento.VALE` no valor do
  crédito + a diferença na forma escolhida (ou sobra devolvida ao cliente). Assim
  estoque, fechamento, dashboard e CMV batem sem caso especial. São **duas
  transações**: se a venda nova falhar, o crédito existe legitimamente (mercadoria
  voltou) e a mensagem manda concluir a compra pelo PDV.
- **Dashboard é líquido de devoluções**: `carregarVisao` desconta valor e peças
  devolvidas do faturamento/unidades (período atual E anterior, para o delta
  comparar igual com igual). Nº de vendas e ticket médio ficam brutos de propósito
  (a venda aconteceu; ticket é o valor médio no balcão). Tooltip no card de
  faturamento mostra o desconto. `VisaoDashboard` expõe
  `devolucoesQuantidade`/`devolucoesValor`.

**Garantia** (`domain/model/devolucao/GarantiaRegras`)
- `produto.garantia_dias` (opcional, campo no formulário). Vencimento é **derivado**
  (conclusão da venda + prazo), nunca gravado por venda. Informativa: a tela de
  devoluções mostra "Garantia até dd/mm/aaaa"/"vencida", mas **não bloqueia** — defeito
  segue o CDC, gosto segue a política da loja.

**CMV e custo** (`CmvRepository`/`JpaCmvRepository`, `DashboardService.resumoCmv`)
- Campo **Preço de custo voltou ao formulário como opcional**, com a máscara 0,00
  (`MoedaTextFormatter`). Custo 0 = não informado → produto fica FORA do CMV e da margem.
- Tela de Estoque mostra (só p/ quem tem `VER_RELATORIO_FINANCEIRO`): CMV do mês,
  estoque a custo e quantos produtos estão sem custo (fora da conta).
- CMV = vendido×custo − devolvido×custo, no período. Em JPQL (não SQL nativo) de
  propósito: parâmetros `Instant` precisam do mesmo formato de texto que o Hibernate
  grava (`date_class=text`).

**⚠️ Bug corrigido na V6** (importante para o padrão de construtores reduzidos):
`JpaConcluirVendaRepository`/`EstoqueService` reconstruíam `Produto` com a forma
reduzida ao sincronizar quantidade — **cada venda concluída apagava NCM/CFOP** do
produto. Agora existe `Produto.comQuantidade(...)`, que preserva tudo. **Use-o** ao
mudar quantidade; nunca reconstrua o record na mão para isso.

**Exportação para Excel** (`Configurações → Backup`)
- `reports/XlsxWriter`: escreve .xlsx **sem dependência externa** (é um ZIP com XML).
  Apache POI custaria ~15 MB no jar; não se justifica só para exportar dados.
  Suporta abas, cabeçalho congelado, autofiltro, largura por conteúdo, moeda e datas.
- `reports/XlsxExportacaoDadosAdapter` (port `ExportacaoDadosPort`): 9 abas por SQL
  direto, no mesmo padrão do `JasperRelatorioExportAdapter`. Exige `CONFIGURAR_SISTEMA`
  (é o banco inteiro, inclui auditoria), não a permissão de relatórios.

**Produtos** (`presentation/produto/ProdutoFormController`, `ProdutoService`, `fxml/produto-form.fxml`)
- "Novo produto": **sem preço de custo, sem margem** no formulário; **código gerado
  automaticamente** (`ProdutoService.gerarCodigoUnico`, formato `P` + base36). Edição
  preserva o código.
- **Sem campo de imagem** (removido do formulário). A coluna `imagem_path` continua no
  banco e o controller **repassa a imagem existente ao editar** — remover o campo da
  tela não pode apagar o dado de quem já tinha.
- **Preço com máscara de centavos** (`presentation/component/MoedaTextFormatter`):
  digita-se só dígitos, entram pela direita (`4`,`9`,`9`,`0` → `49,90`). Acaba com a
  ambiguidade de "50" ser R$ 50 ou R$ 0,50. O formulário recusa preço zero — o serviço
  aceita `>= 0`, então a exigência vive na tela.

**Estoque** (`presentation/estoque/`, `fxml/estoque-movimento.fxml`)
- Modal de movimentação simplificado (**Adicionar / Ajuste / Histórico**) e refeito em
  **layout horizontal** (form à esquerda, histórico sempre visível à direita), via
  `AppModal.show(..., wide=true)`.

**Diálogos**
- `AppDialogs.confirmar(...)` (Alert estilizado). Cancelar venda usa isso.

**Sistema**
- Ícone próprio (janela/header). Usuário **dev/dev** (migration V4, BCrypt, ADMIN).

Histórico de commits relevantes: `60b3310` (refactor grande), `c31084c` (colaborador —
campo unificado/dashboard), `cdbc60e` (etiqueta/diálogos/nota/auditoria), `9d70043`
(Leitor/Digitar, auditoria diária, código auto, ícone, dev).

---

## 7. Como verificar mudanças (sem depender só de screenshot)

A automação de GUI por cliques é frágil (e não usar se o dono estiver em call). Prefira
verificação **determinística** via `jshell` com o jar no classpath:
```bash
"C:/Program Files/Java/jdk-22/bin/jshell.exe" --class-path "target/sistema-1.0-SNAPSHOT.jar" script.jsh
```
Padrão: `var ctx = br.sistema.config.AppContext.create(true); ctx.authenticationService().login("admin","Admin@123".toCharArray()); ...`.
Assim já validamos: bip (adiciona/incrementa/erro), login dev, auditoria diária,
geração e **decodificação** de código de barras, e geração de PDFs (`%PDF-`).

---

## 7.1 Emissão fiscal — o que falta para valer de verdade

A estrutura está pronta; **nenhuma nota tem valor fiscal ainda**. Ordem sugerida:

1. **Escolher o provedor** (bloqueante). Gateway REST de terceiro é o caminho para uma
   loja só — Java 21 já tem `HttpClient` nativo e o ZXing do pom resolve o QR Code;
   falta só um parser JSON. Gateway *gratuito em produção* praticamente não existe:
   o que há é sandbox grátis, free tier limitado ou trial. Confirmar antes de prometer.
2. **Dados da loja** (bloqueante, e não é código): CNPJ, IE, regime, **CSC + CSC ID** e
   **certificado digital A1**. Sem CSC não há NFC-e.
3. `HttpApiFiscalEmissorAdapter` + seleção por `application.properties`
   (`sistema.fiscal.provider=stub|api`), mantendo o Stub para dev.
4. **Credenciais fora do banco**: o backup copia o `.db` inteiro. CSC, senha do
   certificado e token do provedor **não** podem ir para `configuracao`.
5. DANFE NFC-e em bobina com QR Code (hoje o PDF é A4 genérico) e **guarda dos XMLs por
   5 anos** — o backup atual (`VACUUM INTO` do `.db`) não cobre os XMLs.
6. Cancelamento (prazo de 30 min), **inutilização** de numeração e **contingência
   offline** — a loja precisa vender sem internet.
7. Numeração: hoje `proximoNumero()` é `MAX(numero)+1` global. Com emissão real precisa
   ser por **série + ambiente**, e número consumido sem autorização exige inutilização.
8. CPF do consumidor no PDV — as colunas `venda.consumidor_*` já existem, a captura na
   tela ainda não.

> ⚠️ **NCM, CFOP, CST/CSOSN e alíquotas têm que vir do contador da loja.** O código
> confere formato e dígito verificador, nunca se o código escolhido é o correto.
> E: homologação antes de produção, sempre.

## 8. Pendências / possíveis próximos passos (NÃO feitos)

- **Dashboard rico**: filtros de período na tela, "Personalizar Dashboard" (blocos
  selecionáveis — já existe `DashboardService.carregarVisao(periodo, blocos)` no backend),
  gráficos por categoria/forma de pagamento/horário.
- **Revisão visual geral** completa (só as telas tocadas foram polidas).
- **Testes de integração** gated (`SISTEMA_IT_DB`) ainda usam configuração antiga —
  migrar para SQLite in-memory.
- **Confirmar impressão real** de etiqueta/recibo com hardware (impressora/leitor).
- **Leitor Code to PC**: no app, ativar sufixo **Enter** após o código deixa a leitura
  instantânea; o modo Leitor já funciona sem Enter (adiciona ao "assentar").
- Sons do PDV (`resources/sounds/pdv-ok.wav` / `pdv-error.wav`) — conferir se existem.

## 9. Regras de ouro para a próxima IA

1. Rode `mvn test` antes e depois; mantenha **443/0** (3 pulados).
2. Não quebre as regras ArchUnit nem o `FxmlBindingTest` (seção 3).
3. Reutilize componentes/serviços existentes; não crie telas/serviços paralelos.
4. Não altere regras de negócio sem necessidade; preserve o fluxo de vendas.
5. Mudou cor/estilo? Mexa nos **tokens** (`theme.css`), não hardcode.
6. Verifique de forma determinística (jshell), não só "deveria funcionar".
