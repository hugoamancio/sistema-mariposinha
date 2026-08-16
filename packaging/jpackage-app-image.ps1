param(
    [string]$JarGlob = "target/sistema-*-SNAPSHOT.jar",
    [string]$OutputDir = "target/installer",
    [string]$AppName = "Sistema",
    [string]$Vendor = "br.sistema",
    [string]$IconPath = "src/main/resources/icons/app-icon-256.png"
)

# ASCII puro de proposito: o PowerShell 5.1 le .ps1 sem BOM como ANSI, e
# qualquer travessao/acento vira lixo que pode quebrar o parse do script.

$ErrorActionPreference = "Stop"

# Ignora os subprodutos do shade-plugin: 'original-*' e o jar sem dependencias
# (nao roda sozinho) e '*-shaded' e copia identica do principal.
$jar = Get-ChildItem -Path $JarGlob |
    Where-Object { $_.Name -notlike "original-*" -and $_.Name -notlike "*-shaded.jar" } |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1
if (-not $jar) {
    Write-Error "JAR nao encontrado: $JarGlob - execute mvn package primeiro."
}

New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null

# jpackage copia o diretorio --input INTEIRO para dentro do app.
# Apontar para target/ levava junto classes/, test-classes/, surefire-reports/
# e duas copias extras do jar de 70 MB - cerca de 144 MB de peso morto no
# instalador. Por isso o jar vai sozinho para um diretorio de staging.
$staging = Join-Path $OutputDir "_staging"
if (Test-Path $staging) { Remove-Item -Recurse -Force $staging }
New-Item -ItemType Directory -Force -Path $staging | Out-Null
Copy-Item $jar.FullName -Destination $staging

$jpackageArgs = @(
    "--type", "app-image",
    "--name", $AppName,
    "--vendor", $Vendor,
    "--input", $staging,
    "--main-jar", $jar.Name,
    "--main-class", "br.sistema.Bootstrap",
    "--dest", $OutputDir
)

# jpackage exige .ico no Windows; o projeto guarda PNG. So passa o icone se
# houver um .ico ao lado - sem ele o app usa o icone padrao do Java, e a
# janela continua com o icone proprio (definido em SistemaApp).
$ico = [System.IO.Path]::ChangeExtension($IconPath, ".ico")
if (Test-Path $ico) {
    $jpackageArgs += @("--icon", $ico)
} else {
    Write-Host "Aviso: $ico nao encontrado - app-image saira com o icone padrao do Java."
}

Write-Host "jpackage $($jpackageArgs -join ' ')"
& jpackage @jpackageArgs
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Remove-Item -Recurse -Force $staging

$tamanho = (Get-ChildItem -Recurse (Join-Path $OutputDir $AppName) | Measure-Object -Property Length -Sum).Sum
$mb = [math]::Round($tamanho / 1MB)
Write-Host "App-image gerado em $OutputDir ($mb MB)"
