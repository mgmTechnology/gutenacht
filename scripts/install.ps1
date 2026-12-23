<#
.SYNOPSIS
  Installiert die Debug-APK per USB auf dem angeschlossenen Handy und startet die App.
  Ohne -Model muss genau ein freigegebenes Geraet verbunden sein.
  Ausgabe zusaetzlich in logs\install.log.
#>
param([string]$Model = '')

$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
New-Item -ItemType Directory -Force -Path 'logs' | Out-Null
$log = 'logs\install.log'
"Start $(Get-Date -Format s)" | Set-Content -Encoding UTF8 $log

function Write-Log([string]$Text) {
    Write-Host $Text
    $Text | Add-Content -Encoding UTF8 $log
}

$apk = 'app\build\outputs\apk\debug\app-debug.apk'
if (-not (Test-Path $apk)) { Write-Log 'FEHLER: APK fehlt, zuerst build.cmd ausfuehren.'; exit 1 }

# SDK wie Gradle bestimmen: local.properties, ANDROID_HOME, Standardpfad.
$sdk = $env:ANDROID_HOME
if (Test-Path 'local.properties') {
    $line = Get-Content 'local.properties' | Where-Object { $_ -like 'sdk.dir=*' } | Select-Object -First 1
    if ($line) { $sdk = $line.Substring(8).Replace('\:', ':').Replace('\\', '\') }
}
if (-not $sdk) { $sdk = 'C:\Dev\Android\SDK' }
$adb = Join-Path $sdk 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) { Write-Log "FEHLER: adb nicht gefunden unter $adb"; exit 1 }

$devices = @(& $adb devices -l 2>&1 | ForEach-Object { "$_" })
$devices | ForEach-Object { Write-Log $_ }
$found = @($devices | Where-Object { $_ -match '\sdevice\s.*model:' })
if ($Model) { $found = @($found | Where-Object { $_ -match "model:$Model(\s|$)" }) }
if ($found.Count -ne 1) {
    Write-Log "FEHLER: $($found.Count) passende Geraete. Genau ein Handy anschliessen und USB-Debugging zulassen."
    Write-Log 'ERGEBNIS=FEHLER'
    exit 1
}
$match = $found[0]
$serial = ($match -split '\s+')[0]

$result = @(& $adb -s $serial install -r $apk 2>&1 | ForEach-Object { "$_" })
$result | ForEach-Object { Write-Log $_ }
if ($result -match '^\s*Success\s*$') {
    & $adb -s $serial shell am start -n de.gutenacht/.ui.MainActivity 2>&1 | ForEach-Object { Write-Log "$_" }
    Write-Log 'ERGEBNIS=OK'
    exit 0
}
if ($result -match 'INSTALL_FAILED_USER_RESTRICTED') {
    & $adb -s $serial push $apk /sdcard/Download/GuteNacht-debug.apk 2>&1 | ForEach-Object { Write-Log "$_" }
    Write-Log 'HyperOS blockiert die Installation. APK liegt am Handy unter Download/GuteNacht-debug.apk.'
}
Write-Log 'ERGEBNIS=FEHLER'
exit 1
