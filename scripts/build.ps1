<#
.SYNOPSIS
  Testet, prueft (Lint) und baut die Debug-APK, schreibt die Ausgabe nach logs\build.log.
#>
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

# Ohne java im PATH das JDK von Android Studio verwenden.
if (-not $env:JAVA_HOME -and -not (Get-Command java -ErrorAction SilentlyContinue)) {
    $jbr = Join-Path $env:ProgramFiles 'Android\Android Studio\jbr'
    if (Test-Path $jbr) { $env:JAVA_HOME = $jbr }
}
# local.properties hat Vorrang; sonst Standardpfad dieses Rechners eintragen.
if (-not (Test-Path 'local.properties') -and (Test-Path 'C:\Dev\Android\SDK')) {
    'sdk.dir=C\:\\Dev\\Android\\SDK' | Set-Content -Encoding ascii 'local.properties'
}

New-Item -ItemType Directory -Force -Path 'logs' | Out-Null
& .\gradlew.bat testDebugUnitTest lintDebug assembleDebug --console=plain 2>&1 |
    ForEach-Object { "$_" } | Tee-Object -Variable output
$code = $LASTEXITCODE
@($output) + "EXITCODE=$code" | Set-Content -Encoding UTF8 'logs\build.log'
# Einmalige Installation, wenn eine Anforderungsdatei vorliegt (nicht versioniert).
if ($code -eq 0 -and (Test-Path 'install.request')) {
    Remove-Item 'install.request'
    powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'install.ps1')
}
exit $code
