param([switch]$Restart, [string]$WandrousJar)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$lab = Join-Path $root '.build-temp/fase8-lab'
if ($WandrousJar) { $lab = Join-Path $root '.build-temp/fase8-arcana' }
if (-not (Test-Path $lab)) {
    New-Item -ItemType Directory -Path $lab | Out-Null
    Set-Content -LiteralPath (Join-Path $lab '.mino-lab') -Value 'test'
}
if (-not (Test-Path (Join-Path $lab '.mino-lab'))) { throw "Unknown test directory" }
if ($WandrousJar) {
    $mods = Join-Path $lab 'run/mods'
    New-Item -ItemType Directory -Path $mods -Force | Out-Null
    Copy-Item -LiteralPath $WandrousJar -Destination (Join-Path $mods 'wandrous.jar') -Force
    $books = @(Get-ChildItem -LiteralPath (Split-Path -Parent $WandrousJar) -Filter 'modonomicon-*.jar' -File)
    if ($books.Count -ne 1) { throw 'Expected one Modonomicon JAR next to Wandrous' }
    Copy-Item -LiteralPath $books[0].FullName -Destination (Join-Path $mods 'modonomicon.jar') -Force
}
$env:MINO_WANDROUS = if ($WandrousJar) { 'true' } else { 'false' }
foreach ($file in 'build.gradle','gradle.properties','settings.gradle','gradlew.bat','gradle') {
    Copy-Item -LiteralPath (Join-Path $root $file) -Destination $lab -Force -Recurse
}
$source = Join-Path $lab 'src'
New-Item -ItemType Directory -Path $source -Force | Out-Null
Copy-Item -LiteralPath (Join-Path $root 'src/main') -Destination $source -Recurse -Force
$tests = Join-Path $source 'main/java/com/minecopilot/companion'
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'ArcanaTest.java') -Destination $tests -Force
if (!$WandrousJar) {
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'Phase8Test.java') -Destination $tests -Force
}
$structures = Join-Path $source 'main/resources/data/minecopilot/structure'
New-Item -ItemType Directory -Path $structures -Force | Out-Null
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'audit.nbt') -Destination $structures -Force
$config = Join-Path $lab 'run/config'
New-Item -ItemType Directory -Path $config -Force | Out-Null
$settings = @('[autonomy]','allowMining=true')
if ($WandrousJar) { $settings += @('[privacy]','shareCompanionInventory=true','shareInventory=true') }
Set-Content -LiteralPath (Join-Path $config 'minecopilot-general.toml') -Value $settings -Encoding Ascii
$env:MINO_RESTART = if ($Restart) { 'true' } else { 'false' }
Push-Location $lab
try {
    $testPassed = $false
    .\gradlew.bat --offline --console=plain runGameTestServer | ForEach-Object {
        if ($_ -match 'All [1-9][0-9]* required tests passed') { $testPassed = $true }
        $_
    }
    if ($LASTEXITCODE -ne 0 -or !$testPassed) { throw 'NeoForge did not confirm all GameTests passed' }
} finally {
    Pop-Location
}
