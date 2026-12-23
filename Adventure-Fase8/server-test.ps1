param([switch]$Restart)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$lab = Join-Path $root '.build-temp/fase8-lab'
if (-not (Test-Path $lab)) {
    New-Item -ItemType Directory -Path $lab | Out-Null
    Set-Content -LiteralPath (Join-Path $lab '.mino-lab') -Value 'test'
}
if (-not (Test-Path (Join-Path $lab '.mino-lab'))) { throw "Unknown test directory" }
foreach ($file in 'build.gradle','gradle.properties','settings.gradle','gradlew.bat','gradle') {
    Copy-Item -LiteralPath (Join-Path $root $file) -Destination $lab -Force -Recurse
}
$source = Join-Path $lab 'src'
New-Item -ItemType Directory -Path $source -Force | Out-Null
Copy-Item -LiteralPath (Join-Path $root 'src/main') -Destination $source -Recurse -Force
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'Phase8Test.java') -Destination (Join-Path $source 'main/java/com/minecopilot/companion') -Force
$structures = Join-Path $source 'main/resources/data/minecopilot/structure'
New-Item -ItemType Directory -Path $structures -Force | Out-Null
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'audit.nbt') -Destination $structures -Force
$config = Join-Path $lab 'run/config'
New-Item -ItemType Directory -Path $config -Force | Out-Null
Set-Content -LiteralPath (Join-Path $config 'minecopilot-general.toml') -Value @('[autonomy]','allowMining=true') -Encoding Ascii
$env:MINO_RESTART = if ($Restart) { 'true' } else { 'false' }
Push-Location $lab
try {
    .\gradlew.bat --offline --console=plain runGameTestServer
    if ($LASTEXITCODE -ne 0) { throw 'NeoForge GameTest failed' }
} finally {
    Pop-Location
}
