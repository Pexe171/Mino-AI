# Cria um backup datado do projeto (sem build/, run/ e caches).
# Uso: powershell -ExecutionPolicy Bypass -File scripts/backup.ps1 [-Label "fase-1"]
param(
    [string]$Label = "manual"
)

$root = Split-Path -Parent $PSScriptRoot
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$backupDir = Join-Path $root "backups"
New-Item -ItemType Directory -Force -Path $backupDir | Out-Null
$zip = Join-Path $backupDir "minecopilot-$Label-$stamp.zip"

$exclude = @("build", "run", "runs", ".gradle", ".git", "backups", "releases", "repo")
$items = Get-ChildItem -Path $root -Force | Where-Object { $exclude -notcontains $_.Name }

$temp = Join-Path $env:TEMP "minecopilot-backup-$stamp"
New-Item -ItemType Directory -Force -Path $temp | Out-Null
foreach ($item in $items) {
    Copy-Item -Path $item.FullName -Destination $temp -Recurse -Force -ErrorAction SilentlyContinue
}

Compress-Archive -Path (Join-Path $temp "*") -DestinationPath $zip -Force
Remove-Item -Path $temp -Recurse -Force -ErrorAction SilentlyContinue

Write-Host "Backup criado: $zip"
