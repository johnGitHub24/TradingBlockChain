# TradingBlockChain 測試設計

## 閘門

| 層 | 入口 | 說明 |
|----|------|------|
| Unit + Integration | `.\scripts\check.ps1` | `test` 排除 `integration`；`integrationTest` 含 tag |
| Runtime Smoke | `docs/run-*.ps1` | 真開埠；見公版 `testing.md` Demo-ready |

## Case 一覽（單元 ↔ 整合成對）

| Case ID | 單元 | 整合 | 行為 |
|---------|------|------|------|
| ACCOUNT-001 | （開戶走整合） | `TradingFlowIntegrationTest#createAccount` | 建立帳戶 |
| WALLET-001 | `WalletTest` | deposit 於 ORDER-001／002 | 凍結／入金 |
| ORDER-001 | — | `matchAndVerifyChain` | 買賣撮合＋鏈驗證 |
| ORDER-002 | — | `cancelAndIdempotency` | 取消＋冪等回放 |
| MATCH-001 | `PriceTimePriorityTest` | ORDER-001 | 價格時間優先 |
| RISK-001 | `RiskServiceTest` | ORDER-001 餘額不足路徑可擴 | 名目／餘額 |
| CHAIN-001 | `BlockHashCalculatorTest` | ORDER-001 verify | Hash／竄改可偵 |
| TRACE-001 | `CodeTraceMapTest` | — | code-trace 對齊 |
| STORY-001 | `StoryCodeMapTest` | — | story-code.json（首頁「▼ 重點程式」展開，9 組全涵蓋）雙向對齊：頁面每個 data-ref／data-peek 都有說明；每筆說明都對得到頁面，且指向真實存在的類別／方法 |
| AUTH-001 | — | `AuthBolaIntegrationTest#loginJwt` | JWT 登入 |
| AUTH-002 | — | `AuthBolaIntegrationTest#bolaRejectsForeignDeposit` | BOLA 403 |
| LEDGER-001 | `DoubleEntryLedgerServiceTest` | — （成交／入金路徑由 ORDER-001、ACCOUNT-001 間接覆蓋） | 雙式記帳：依資產分組平衡後過帳 |
| LEDGER-002 | `DoubleEntryLedgerServiceTest` | — | 跨資產巧合、單一資產不平衡、列數不足、缺資產 → 整筆拒絕 |
| OUTBOX-001 | `OutboxRelayTest` | （成交／入金整合路徑寫入 outbox） | Outbox Relay |
| TRANSFER-001 | `MockChainGatewayTest`（CHAIN-MOCK-001／002） | `OnChainTransferIntegrationTest#transferFlow` | 鏈上入金＋轉帳＋帳本＋verify |
| TRANSFER-002 | — | `OnChainTransferIntegrationTest#bolaFromAccount` | 不可冒用他人 fromAccountId |

## Runtime Smoke（真開埠）

| 步驟 | 指令 | 通過訊號 |
|------|------|----------|
| L0 | `.\docs\run-l0-smoke.ps1` | `ALL_L0_SMOKE_OK`（含 demo-entry／SVP） |
| L1 | `.\docs\run-smoke-l1.ps1` | API + UI automation=PASS |
| UI | `.\docs\run-ui-smoke.ps1`（新建可加 `-Headed`） | `ALL_UI_SMOKE_OK` |
| Release | `.\docs\run-release-gate.ps1`（bootRun UP；可 `-SkipCheck`） | `ALL_RELEASE_GATE_OK` |
| Runner 對齊 | `.\docs\verify-runner-served.ps1` | `ALL_RUNNER_SERVED_OK` |

## 本機

```powershell
.\scripts\check.ps1
.\gradlew.bat bootRun
# 另開：.\docs\run-release-gate.ps1 -SkipCheck
```
