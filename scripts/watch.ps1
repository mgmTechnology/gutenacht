<#
.SYNOPSIS
  Baut automatisch, sobald sich der Commit im Projektordner aendert. Ende mit Strg+C.
#>
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$last = ''
while ($true) {
    $head = (git rev-parse HEAD 2>$null)
    if ($head -and $head -ne $last) {
        $last = $head
        Write-Host "==> Baue $head" -ForegroundColor Cyan
        powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'build.ps1')
        "$head" | Set-Content -Encoding ascii 'logs\built-commit.txt'
        Write-Host "==> Warte auf neue Aenderungen ..." -ForegroundColor Cyan
    }
    Start-Sleep -Seconds 5
}
