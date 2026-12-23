# Empacota a versao distribuivel em releases/.
# - Mod JAR ja compilado (build/libs)
# - Pacote separado com a versao distribuivel
# - Fonte completo em ZIP
# Uso: powershell -ExecutionPolicy Bypass -File scripts/package.ps1
param(
    [string]$Version = ""
)

$root = Split-Path -Parent $PSScriptRoot
$gradleProps = Get-Content (Join-Path $root "gradle.properties") -Raw
if (-not $Version) {
    $match = [regex]::Match($gradleProps, "mod_version=([^\r\n]+)")
    $Version = if ($match.Success) { $match.Groups[1].Value.Trim() } else { "dev" }
}
$date = Get-Date -Format "yyyy-MM-dd"
$releaseDir = Join-Path $root "releases\v$Version"
New-Item -ItemType Directory -Force -Path $releaseDir | Out-Null

$jar = Get-ChildItem -Path (Join-Path $root "build\libs") -Filter "minecopilot-$Version*.jar" -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -notmatch "sources|javadoc" } | Select-Object -First 1
if (-not $jar) {
    Write-Error "JAR nao encontrado em build/libs. Rode 'gradlew build' antes."
    exit 1
}

# Nunca empacotar credenciais: so arquivos reais de chaves, nunca codigo-fonte.
# A varredura cobre apenas o que vai para os pacotes (fontes, docs, scripts e recursos);
# artefatos compilados em build/ nao entram na release.
$scanRoots = @("src", "docs", "scripts") | ForEach-Object { Join-Path $root $_ } |
    Where-Object { Test-Path $_ }
$forbidden = Get-ChildItem -Path $scanRoots -Recurse -Force -File -ErrorAction SilentlyContinue |
    Where-Object {
        $_.Name -match "^minecopilot.*secrets.*\.json$" -or
        $_.Name -match "\.key$" -or
        ($_.Name -match "secrets" -and $_.Extension -notin @(".java", ".md", ".kt", ".ps1"))
    }
if ($forbidden) {
    Write-Error ("Arquivos potencialmente sensiveis encontrados; remova-os antes de empacotar:`n" + ($forbidden.FullName -join "`n"))
    exit 1
}

Copy-Item $jar.FullName (Join-Path $releaseDir $jar.Name) -Force
$hash = (Get-FileHash $jar.FullName -Algorithm SHA256).Hash
"$hash  $($jar.Name)" | Set-Content (Join-Path $releaseDir "$($jar.Name).sha256")

# Pacote separado da versao distribuivel (jar + README + CHANGELOG + LICENSE + docs)
# A montagem acontece dentro do projeto (.build-temp), nunca na pasta temporaria do sistema.
$workDir = Join-Path $root ".build-temp"
$dist = Join-Path $workDir "dist-$Version"
Remove-Item $dist -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $dist | Out-Null
Copy-Item $jar.FullName $dist
foreach ($file in @("README.md", "CHANGELOG.md", "LICENSE")) {
    Copy-Item (Join-Path $root $file) $dist
}
Copy-Item (Join-Path $root "docs") (Join-Path $dist "docs") -Recurse
$distZip = Join-Path $releaseDir "minecopilot-$Version-distribuicao-$date.zip"
Compress-Archive -Path (Join-Path $dist "*") -DestinationPath $distZip -Force
Remove-Item $dist -Recurse -Force

# Codigo-fonte completo
$sourceZip = Join-Path $releaseDir "minecopilot-$Version-fonte-$date.zip"
$exclude = @("build", "run", "runs", ".gradle", ".git", "backups", "releases", "repo", ".build-temp")
$temp = Join-Path $workDir "src-$Version"
Remove-Item $temp -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $temp | Out-Null
Get-ChildItem -Path $root -Force | Where-Object { $exclude -notcontains $_.Name } |
    ForEach-Object { Copy-Item $_.FullName $temp -Recurse -Force -ErrorAction SilentlyContinue }
Compress-Archive -Path (Join-Path $temp "*") -DestinationPath $sourceZip -Force
Remove-Item $temp -Recurse -Force

Write-Host "Release v$Version gerada em $releaseDir"
Write-Host " - JAR: $($jar.Name)"
Write-Host " - Distribuicao: $(Split-Path $distZip -Leaf)"
Write-Host " - Fonte: $(Split-Path $sourceZip -Leaf)"
Write-Host " - SHA256: $hash"
