# Sistema Local de Gerenciamento de Loja

Aplicação desktop em Java 21 + JavaFX com banco local SQLite, Flyway e JPA/Hibernate.

## Visão rápida da raiz

```text
Sistema/
├── pom.xml
├── README.md
├── packaging/
│   ├── jpackage-app-image.ps1
│   └── windows-installer.md
├── src/
│   ├── main/
│   │   ├── java/br/sistema/
│   │   └── resources/
│   └── test/
└── target/
```

### Onde fica cada coisa

- `pom.xml`: dependências, plugins e comandos Maven.
- `src\main\java\br\sistema\Bootstrap.java`: ponto de entrada da aplicação.
- `src\main\java\br\sistema\presentation\`: telas, controllers e componentes JavaFX.
- `src\main\java\br\sistema\application\`: casos de uso, serviços e portas.
- `src\main\java\br\sistema\domain\`: regras e modelos de negócio.
- `src\main\java\br\sistema\infrastructure\`: persistência, backup, impressão, fiscal e integrações.
- `src\main\java\br\sistema\config\`: carregamento de config e montagem dos serviços.
- `src\main\resources\fxml\`: telas JavaFX.
- `src\main\resources\styles\` e `src\main\resources\css\`: tema e estilos.
- `src\main\resources\sounds\`: sons da interface.
- `src\main\resources\reports\`: templates JasperReports.
- `src\main\resources\db\migration\`: scripts Flyway do banco.
- `src\test\java\`: testes unitários, de integração e de arquitetura.
- `packaging\`: scripts e docs para empacotamento Windows.

## O que precisa estar instalado

### Obrigatório

- **JDK 21**
- **Maven 3.9+**

### Opcional

- **Git** para clonar o repositório
- **jpackage** e **WiX Toolset 3+** se quiser gerar instalador/app-image no Windows

> O JavaFX já vem como dependência Maven; não precisa instalar separado para desenvolvimento normal.

## Banco de dados

O projeto agora usa **SQLite local em arquivo**.

- Arquivo padrão: `data\sistema.db`
- Dialeto: `org.hibernate.community.dialect.SQLiteDialect`
- Migrações: `src\main\resources\db\migration\`
- `db.username` e `db.password` ficaram só por compatibilidade; o SQLite não usa autenticação de servidor.

### Precisa de servidor de banco?

**Não.**

- Não existe PostgreSQL/H2/SQLite servidor para subir.
- O banco é um arquivo local.
- A aplicação cria a pasta do banco ao iniciar, se necessário.

### Posso rodar sem banco?

**Pode compilar, mas não iniciar a aplicação.**

Na primeira execução, o arquivo do banco é criado e o Flyway aplica o schema.

## Como rodar

Na raiz do projeto:

### 1) Compilar

```powershell
mvn clean package -DskipTests
```

### 2) Rodar as migrações

```powershell
java -jar target\sistema-1.0-SNAPSHOT.jar --migrate
```

### 3) Abrir a interface

```powershell
mvn javafx:run
```

Ou pelo JAR:

```powershell
java -jar target\sistema-1.0-SNAPSHOT.jar --gui
```

## Comandos úteis

- `java -jar target\sistema-1.0-SNAPSHOT.jar --check-only`
- `java -jar target\sistema-1.0-SNAPSHOT.jar --migrate`
- `java -jar target\sistema-1.0-SNAPSHOT.jar --gui`
- `java -jar target\sistema-1.0-SNAPSHOT.jar --backup-test`
- `java -jar target\sistema-1.0-SNAPSHOT.jar --dashboard-test`

## Login inicial

O seed de desenvolvimento cria o usuário:

- login: `admin`
- senha: `Admin@123`

Troque essa senha antes de usar em produção.

## Backup

O backup agora é um ZIP contendo o arquivo `sistema.db`.

Arquivos ficam em:

- `%APPDATA%\Sistema\backups\` no Windows
- `~/.sistema/backups` como fallback

## Observações

- O main class do JAR é `br.sistema.Bootstrap`.
- A interface JavaFX fica em `br.sistema.presentation.app.SistemaApp`.
- Se quiser logs de dev, rode com `--env=dev` ou `SISTEMA_ENV=dev`.
- Para instalador Windows, veja `packaging\windows-installer.md`.
