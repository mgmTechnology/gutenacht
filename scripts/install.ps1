<#
.SYNOPSIS
  Installiert die Debug-APK per USB auf dem Redmi Note 17 und startet die App.
  Ausgabe zusaetzlich in logs\install.log.
#>
param([string]$Model = '26012RN62Y')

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
$match = $devices | Where-Object { $_ -match "\sdevice\s.*model:$Model(\s|$)" } | Select-Object -First 1
if (-not $match) {
    Write-Log "FEHLER: Kein freigegebenes Geraet mit Modell $Model. USB-Debugging pruefen und am Handy zulassen."
    exit 1
}
$serial = ($match -split '\s+')[0]

$result = @(& $adb -s $serial install -r $apk 2>&1 | ForEach-Object { "$_" })
$result | ForEach-Object { Write-Log $_ }
if ($result -match '^\s*Success\s*$') {
    & $adb -s $serial shell am start -n de.gutenacht/.ui.MainActivity 2>&1 | ForEach-Object { Write-Log "$_" }
    # Diagnose: welche App stellt den naechsten "Wecker"?
    & $adb -s $serial shell dumpsys alarm 2>&1 | Select-String 'Next alarm clock information' -Context 0,6 |
        ForEach-Object { Write-Log $_.Line; $_.Context.PostContext | ForEach-Object { Write-Log $_ } }
    Write-Log '--- Wecker-Eintraege ---'
    & $adb -s $serial shell dumpsys alarm 2>&1 | Select-String 'Alarm clock:' -Context 6,4 | Select-Object -First 8 |
        ForEach-Object { $_.Context.PreContext + $_.Line + $_.Context.PostContext | ForEach-Object { Write-Log $_ } }
    Write-Log 'ERGEBNIS=OK'
    exit 0
}
if ($result -match 'INSTALL_FAILED_USER_RESTRICTED') {
    & $adb -s $serial push $apk /sdcard/Download/GuteNacht-debug.apk 2>&1 | ForEach-Object { Write-Log "$_" }
    Write-Log 'HyperOS blockiert die Installation. APK liegt am Handy unter Download/GuteNacht-debug.apk.'
}
Write-Log 'ERGEBNIS=FEHLER'
exit 1
