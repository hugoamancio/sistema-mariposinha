param(
    [string]$JarGlob = "target/sistema-*.jar",
    [string]$OutputDir = "target/installer",
    [string]$AppName = "Sistema",
    [string]$Vendor = "br.sistema"
)

$ErrorActionPreference = "Stop"
$jar = Get-ChildItem -Path $JarGlob | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $jar) {
    Write-Error "JAR não encontrado: $JarGlob — execute mvn package primeiro."
}

New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null

# Ajuste --module-path se o host exigir módulos JavaFX explícitos (JDK 21 + OpenJFX).
$jpackageArgs = @(
    "--type", "app-image",
    "--name", $AppName,
    "--vendor", $Vendor,
    "--input", $jar.DirectoryName,
    "--main-jar", $jar.Name,
    "--main-class", "br.sistema.Bootstrap",
    "--dest", $OutputDir
)

Write-Host "jpackage $($jpackageArgs -join ' ')"
& jpackage @jpackageArgs
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "App-image gerado em $OutputDir"
