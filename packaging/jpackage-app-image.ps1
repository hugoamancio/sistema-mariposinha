param(
    [string]$JarGlob = "target/sistema-*-SNAPSHOT.jar",
    [string]$OutputDir = "target/installer",
    [string]$AppName = "Sistema",
    [string]$Vendor = "br.sistema",
    [string]$IconPath = "src/main/resources/icons/app-icon-256.png"
)

$ErrorActionPreference = "Stop"

# Ignora os subprodutos do shade-plugin: 'original-*' é o jar sem dependências
# (não roda sozinho) e '*-shaded' é cópia idêntica do principal.
$jar = Get-ChildItem -Path $JarGlob |
    Where-Object { $_.Name -notlike "original-*" -and $_.Name -notlike "*-shaded.jar" } |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1
if (-not $jar) {
    Write-Error "JAR não encontrado: $JarGlob — execute mvn package primeiro."
}

New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null

# jpackage copia o diretório --input INTEIRO para dentro do app.
# Apontar para target/ levava junto classes/, test-classes/, surefire-reports/ e
# duas cópias extras do jar de 70 MB — cerca de 144 MB de peso morto no
# instalador. Por isso o jar vai sozinho para um diretório de staging.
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

# jpackage exige .ico no Windows; o projeto guarda PNG. Só passa o ícone se
# houver um .ico ao lado — sem ele o app usa o ícone padrão do Java, e a janela
# continua com o ícone próprio (definido em SistemaApp).
$ico = [System.IO.Path]::ChangeExtension($IconPath, ".ico")
if (Test-Path $ico) {
    $jpackageArgs += @("--icon", $ico)
} else {
    Write-Host "Aviso: $ico não encontrado — app-image sairá com o ícone padrão do Java."
}

Write-Host "jpackage $($jpackageArgs -join ' ')"
& jpackage @jpackageArgs
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Remove-Item -Recurse -Force $staging

$tamanho = (Get-ChildItem -Recurse (Join-Path $OutputDir $AppName) | Measure-Object -Property Length -Sum).Sum
Write-Host ("App-image gerado em $OutputDir ({0:N0} MB)" -f ($tamanho / 1MB))
