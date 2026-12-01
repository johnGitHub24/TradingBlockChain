# run-smoke-l1.ps1 - L1 orchestrator: L0 + API + UI（有 UI 時 UI 必跑，非可選）
# Template: eos-minimal/templates/docs/demo-ready/
# 新建專案交付：不得 -SkipUi（除非 optional-frontend: no 且報告 N/A）
param(
    [string]$BaseUrl = 'http://localhost:8099',
    [switch]$SkipUi,
    [switch]$InstallUiDeps
)

. "$PSScriptRoot\smoke-utf8.ps1"
$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot

Write-Host '=== L1 Smoke (L0 + API + UI) ===' -ForegroundColor Yellow

& (Join-Path $here 'run-l0-smoke.ps1') -BaseUrl $BaseUrl
$l0Exit = $LASTEXITCODE
if ($l0Exit -and $l0Exit -ne 0) { exit $l0Exit }

& (Join-Path $here 'run-api-smoke.ps1') -BaseUrl $BaseUrl
$apiExit = $LASTEXITCODE
if ($apiExit -and $apiExit -ne 0) { exit $apiExit }

$uiAuto = 'N/A'
if (-not $SkipUi) {
    $uiArgs = @{ BaseUrl = $BaseUrl }
    if ($InstallUiDeps) { $uiArgs['InstallDeps'] = $true }
    & (Join-Path $here 'run-ui-smoke.ps1') @uiArgs
    $uiExit = $LASTEXITCODE
    if ($uiExit -and $uiExit -ne 0) {
        Write-Host 'UI automation=FAIL' -ForegroundColor Red
        exit $uiExit
    }
    $uiAuto = 'PASS'
}

Write-Host ''
Write-Host '=== L1 Smoke complete ===' -ForegroundColor Green
Write-Host "UI automation=$uiAuto"

