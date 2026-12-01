# run-api-smoke.ps1 - L1 API Runtime Smoke (no Node)
param(
    [string]$BaseUrl = 'http://localhost:8099'
)

. "$PSScriptRoot\smoke-utf8.ps1"
$ErrorActionPreference = 'Stop'
$BaseUrl = $BaseUrl.TrimEnd('/')
$healthUrl = '{0}/actuator/health' -f $BaseUrl

Write-Host "API Smoke L1 -> $BaseUrl" -ForegroundColor Cyan

$h = Invoke-RestMethod -Uri $healthUrl -TimeoutSec 5
if ($h.status -ne 'UP') { throw "health not UP: $($h.status)" }
Write-Host 'health=UP' -ForegroundColor Green

$ui = Invoke-WebRequest -Uri $BaseUrl -UseBasicParsing -TimeoutSec 5
if ($ui.StatusCode -ne 200) { throw "UI home not 200: $($ui.StatusCode)" }
Write-Host 'UI=200' -ForegroundColor Green

$results = @{}
$suffix = [guid]::NewGuid().ToString('N').Substring(0, 8)
$buyer = "smoke_b_$suffix"
$seller = "smoke_s_$suffix"

# ORDER-001 Happy: open accounts, deposit, match, verify chain
$buyAcc = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/accounts" -ContentType 'application/json' -Body (@{
        username = $buyer; password = 'secret12'
    } | ConvertTo-Json)
$sellAcc = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/accounts" -ContentType 'application/json' -Body (@{
        username = $seller; password = 'secret12'
    } | ConvertTo-Json)

$buyPair = '{0}:{1}' -f $buyer, 'secret12'
$sellPair = '{0}:{1}' -f $seller, 'secret12'
$buyAuth = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($buyPair))
$sellAuth = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($sellPair))

Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/wallets/deposit" `
    -Headers @{ Authorization = "Basic $buyAuth"; 'Idempotency-Key' = "smoke-dep-b-$suffix" } `
    -ContentType 'application/json' `
    -Body (@{ accountId = $buyAcc.accountId; asset = 'USDT'; amount = 100000 } | ConvertTo-Json) | Out-Null

Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/wallets/deposit" `
    -Headers @{ Authorization = "Basic $sellAuth"; 'Idempotency-Key' = "smoke-dep-s-$suffix" } `
    -ContentType 'application/json' `
    -Body (@{ accountId = $sellAcc.accountId; asset = 'BTC'; amount = 1 } | ConvertTo-Json) | Out-Null

Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/orders" `
    -Headers @{ Authorization = "Basic $sellAuth"; 'Idempotency-Key' = "smoke-ord-s-$suffix" } `
    -ContentType 'application/json' `
    -Body (@{ accountId = $sellAcc.accountId; symbol = 'BTC-USDT'; side = 'SELL'; price = 50000; quantity = 0.2 } | ConvertTo-Json) | Out-Null

$buyOrder = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/orders" `
    -Headers @{ Authorization = "Basic $buyAuth"; 'Idempotency-Key' = "smoke-ord-b-$suffix" } `
    -ContentType 'application/json' `
    -Body (@{ accountId = $buyAcc.accountId; symbol = 'BTC-USDT'; side = 'BUY'; price = 50000; quantity = 0.2 } | ConvertTo-Json)

if ($buyOrder.status -ne 'FILLED') { throw "ORDER-001 expected FILLED got $($buyOrder.status)" }
$chain = Invoke-RestMethod -Uri "$BaseUrl/api/blockchain/verify"
if (-not $chain.valid) { throw "ORDER-001 chain invalid: $($chain.message)" }
$results['ORDER-001'] = 'FILLED+chain'
Write-Host 'ORDER-001 PASS' -ForegroundColor Green

# RISK-001 Error: insufficient balance
try {
    Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/orders" `
        -Headers @{ Authorization = "Basic $buyAuth" } `
        -ContentType 'application/json' `
        -Body (@{ accountId = $buyAcc.accountId; symbol = 'BTC-USDT'; side = 'BUY'; price = 999999; quantity = 10 } | ConvertTo-Json)
    throw 'RISK-001 expected 4xx'
} catch {
    $resp = $_.Exception.Response
    if ($null -eq $resp) { throw $_ }
    $code = [int]$resp.StatusCode
    if ($code -lt 400 -or $code -ge 500) { throw "RISK-001 unexpected status $code" }
    $results['RISK-001'] = "HTTP $code"
    Write-Host 'RISK-001 PASS' -ForegroundColor Green
}

Write-Host ''
Write-Host 'ALL_API_SMOKE_OK' -ForegroundColor Green
Write-Host ('劇情: ' + (($results.GetEnumerator() | ForEach-Object { '{0}={1}' -f $_.Key, $_.Value }) -join ' ; '))
