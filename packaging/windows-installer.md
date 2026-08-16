# Instalador Windows (jpackage) — Sistema

## Pré-requisitos

- JDK 21+ com `jpackage` no PATH (nesta máquina de dev: `C:\Program Files\Java\jdk-22\bin`)
- WiX Toolset 3+ — **opcional**, só para gerar `.msi`. O app-image funciona sem.

**Não é preciso instalar banco de dados.** O sistema usa SQLite em arquivo
(`data/sistema.db`), criado e migrado sozinho no primeiro uso. A versão anterior deste
documento pedia PostgreSQL — isso ficou obsoleto na migração para SQLite.

## Build

```powershell
$env:JAVA_HOME="C:\Program Files\Java\jdk-22"
& "$env:USERPROFILE\.local-tools\apache-maven-3.9.9\bin\mvn.cmd" clean package '-Dmaven.test.skip=true'
.\packaging\jpackage-app-image.ps1
```

Saída: `target/installer/Sistema/` com `Sistema.exe`.

## Tamanho e consumo (medidos)

| Item | Tamanho |
|---|---|
| Jar shaded | 70 MB |
| Runtime Java embutido | 146 MB |
| **App-image total** | **~216 MB** |
| Banco (≈200 registros) | 152 KB |

Em execução: **~170 MB de RAM** na tela de login, **~0,3% de um núcleo** ocioso.

O jar é grande porque embute Hibernate (31 MB), driver SQLite com binários nativos de
todas as plataformas (25 MB), JasperReports (21 MB) e JavaFX. Nada disso é supérfluo:
JasperReports serve o "Exportar PDF" do Dashboard (`relatorio_*.jrxml`).

> Reduzir o runtime com `jlink --add-modules` levaria os 146 MB para perto de 60 MB,
> mas errar a lista de módulos só aparece como falha em tempo de execução na máquina do
> cliente. Não vale o risco por 80 MB — a menos que haja restrição real de disco.

## Requisito de máquina

Windows 10/11 64 bits, 4 GB de RAM (8 GB confortável), ~500 MB de disco livre,
qualquer processador dual-core da última década. Um mini-PC de escritório
(Intel N100 / Celeron / i3) roda folgado. Não precisa de placa de vídeo dedicada.

## Primeira execução no cliente

1. Copiar a pasta `Sistema/` para a máquina (ou instalar o MSI).
2. Abrir `Sistema.exe` — o banco é criado e migrado automaticamente
   (`app.db.migrateOnStartup=true`).
3. Entrar com `admin` e **trocar a senha antes de usar em produção**.
4. Preencher **Configurações → Emissão fiscal (NFC-e)** com os dados da loja.

## Atualização

1. Backup manual em **Configurações → Backup**.
2. Instalar a nova versão sobre a anterior.
3. As migrações rodam sozinhas na primeira abertura.

## Backup e restauração

Backups em `%APPDATA%\Sistema\backups\` (ZIP com cópia do `.db` via `VACUUM INTO`).
Para restaurar: fechar o sistema, extrair o `.db` do ZIP e substituir `data/sistema.db`.

> O backup cobre **apenas o banco**. Quando a emissão fiscal real entrar, os XMLs das
> notas precisarão de guarda própria por 5 anos — ver seção 7.1 do `HANDOFF.md`.
