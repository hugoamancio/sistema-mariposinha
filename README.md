<h1 align="center">Sistema Mariposinha</h1>

<p align="center">
  <strong>Sistema de gestão para loja de varejo — PDV, estoque, fiscal e auditoria.</strong><br>
  Aplicação desktop que roda offline, sem servidor e sem mensalidade.
</p>

<p align="center">
  <a href="https://github.com/hugoamancio/sistema-mariposinha/actions/workflows/build.yml"><img alt="build" src="https://github.com/hugoamancio/sistema-mariposinha/actions/workflows/build.yml/badge.svg"></a>
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white">
  <img alt="JavaFX" src="https://img.shields.io/badge/JavaFX-21-1f6feb?logo=java&logoColor=white">
  <img alt="SQLite" src="https://img.shields.io/badge/SQLite-local-003B57?logo=sqlite&logoColor=white">
  <img alt="Maven" src="https://img.shields.io/badge/Maven-3.9+-C71A36?logo=apachemaven&logoColor=white">
  <img alt="Licença MIT" src="https://img.shields.io/badge/licen%C3%A7a-MIT-green">
  <a href="https://github.com/hugoamancio/sistema-mariposinha/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/hugoamancio/sistema-mariposinha?color=success"></a>
</p>

<p align="center">
  <a href="https://github.com/hugoamancio/sistema-mariposinha/releases/latest"><strong>⬇ Baixar para Windows</strong></a><br>
  <sub>Executável autocontido — não precisa ter Java instalado.</sub>
</p>

---

## Sobre

O Sistema Mariposinha foi construído para uma loja real. O objetivo era substituir
planilhas e caderno por um sistema completo de frente de caixa, sem depender de
internet, de assinatura mensal ou de um servidor de banco de dados.

Tudo roda na própria máquina do balcão: o banco é um arquivo SQLite, as migrações são
aplicadas automaticamente no primeiro boot e o backup é um ZIP.

## Funcionalidades

| Módulo | O que faz |
|---|---|
| **PDV** | Frente de caixa com leitura de código de barras, múltiplas formas de pagamento e recibo em PDF |
| **Produtos e estoque** | Cadastro, categorias, movimentações de entrada/saída e histórico por item |
| **Etiquetas** | Geração de etiquetas com código de barras (ZXing) prontas para impressão |
| **Devoluções e trocas** | Fluxo de devolução, controle de garantia e reentrada no estoque |
| **Notas fiscais** | Emissão e armazenamento de dados fiscais das vendas |
| **Dashboard** | Indicadores do período, CMV, movimento por hora e resumo por forma de pagamento |
| **Auditoria** | Trilha diária de todas as operações, com filtros e exportação para Excel |
| **Acesso** | Autenticação com BCrypt, papéis, permissões e bloqueio por tentativas |

## Arquitetura

O código segue uma arquitetura em camadas com dependências apontando para dentro — as
regras de negócio não conhecem banco, tela nem framework. As fronteiras são verificadas
automaticamente por testes de **ArchUnit**, então a arquitetura não erode com o tempo.

```
src/main/java/br/sistema/
├── domain/           Regras e modelos de negócio (sem dependência externa)
├── application/      Casos de uso, serviços e portas
├── infrastructure/   Persistência, backup, impressão, fiscal e integrações
├── presentation/     Telas, controllers e componentes JavaFX
├── security/         Autenticação, hashing e sessão
├── config/           Carregamento de configuração e composição dos serviços
└── Bootstrap.java    Ponto de entrada
```

**Stack:** Java 21 · JavaFX 21 · Hibernate/JPA · Flyway · SQLite · HikariCP ·
JasperReports · ZXing · BCrypt · SLF4J/Logback · JUnit 5 · ArchUnit

## Começando

### Pré-requisitos

- JDK 21
- Maven 3.9 ou superior

O JavaFX vem como dependência Maven — não precisa instalar separado.

### Baixar pronto

Se você só quer usar o sistema, baixe o executável na
[página de releases](https://github.com/hugoamancio/sistema-mariposinha/releases/latest)
— o Java já vem embutido. Descompacte e execute `Sistema.exe`.

O resto desta seção é para quem quer compilar a partir do código.

### Instalação

```bash
git clone https://github.com/hugoamancio/sistema-mariposinha.git
cd sistema-mariposinha
mvn clean package -DskipTests
```

### Executando

```bash
java -jar target/sistema-1.0.0.jar --migrate
mvn javafx:run
```

O primeiro comando cria `data/sistema.db` e aplica o schema via Flyway. O segundo abre
a interface. Alternativamente, `java -jar target/sistema-1.0.0.jar --gui`.

### Primeiro acesso

O seed de desenvolvimento cria o usuário `admin` com a senha `Admin@123`.
**Troque essa senha antes de qualquer uso real.**

## Comandos de linha

| Comando | Efeito |
|---|---|
| `--migrate` | Aplica as migrações Flyway pendentes |
| `--gui` | Abre a interface JavaFX |
| `--check-only` | Valida configuração e conexão sem alterar nada |
| `--backup-test` | Executa uma rotina de backup de teste |
| `--dashboard-test` | Roda os cálculos do dashboard e imprime o resultado |

Para logs detalhados, use `--env=dev` ou defina `SISTEMA_ENV=dev`.

## Testes

```bash
mvn test
```

São 67 arquivos de teste cobrindo domínio, casos de uso, persistência, segurança,
relatórios e as regras de arquitetura.

## Banco de dados

Arquivo local em `data/sistema.db`, dialeto `SQLiteDialect` do Hibernate Community.
As migrações ficam em `src/main/resources/db/migration/` e são versionadas de `V1` a `V6`.

O arquivo do banco **não é versionado** — ele contém dados operacionais da loja e é
recriado do zero pelo Flyway na primeira execução.

## Backup

O backup gera um ZIP com o `sistema.db`, salvo em:

- `%APPDATA%\Sistema\backups\` no Windows
- `~/.sistema/backups` como fallback

## Distribuição

Scripts de empacotamento para Windows (jpackage + WiX) ficam em `packaging/`.
Veja [`packaging/windows-installer.md`](packaging/windows-installer.md).

## Documentação

O projeto tem documentação técnica de verdade, além deste README:

- **[Documento de Design de Software (SDD)](docs/SDD.md)** — arquitetura, regras de
  negócio, validações, requisitos funcionais e não funcionais, estratégia de testes,
  segurança e plano de evolução.
- **[Guia de continuidade](docs/HANDOFF.md)** — o estado atual do projeto, convenções
  que não devem ser quebradas e o que ainda falta, para quem for assumir o código.
- **[Empacotamento Windows](packaging/windows-installer.md)** — como gerar o executável.

## Licença

Distribuído sob a licença MIT. Veja [LICENSE](LICENSE).
