# Instalador Windows (JPackage) — Sistema

## Pré-requisitos

- JDK 21 com `jpackage` no PATH
- WiX Toolset 3+ (opcional, necessário para gerar `.msi`)
- PostgreSQL 16+ instalado localmente
- Banco `sistema` criado e usuário configurado em `application.properties` ou `%APPDATA%\Sistema\application-local.properties`

## Build

```powershell
mvn -q package -DskipTests
mvn -q -Pwindows-installer package -DskipTests
.\packaging\jpackage-app-image.ps1
```

Saída esperada: `target/installer/` (app-image; MSI se WiX disponível).

## Primeira execução

1. Aplicar migrações: `java -jar target/sistema-1.0-SNAPSHOT.jar --migrate`
2. Iniciar aplicação: `mvn javafx:run` ou atalho do instalador
3. Login com usuário seed (`admin`) e **alterar a senha** antes de produção

## Atualização (§29)

1. Executar backup manual em **Configurações → Backup**
2. Instalar a nova versão sobre a anterior
3. Executar `--migrate` ou definir `app.db.migrateOnStartup=true`
4. Verificar versão em **Configurações → Sobre**

PostgreSQL **não** é empacotado com o instalador.

## Restauração de backup

Arquivos em `%APPDATA%\Sistema\backups\` (ZIP com `dump.custom`).

```text
pg_restore -d sistema -c dump.custom
```

Consulte a documentação do PostgreSQL para cenários com `-Fc`.
