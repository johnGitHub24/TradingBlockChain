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
| CHAIN-002 | `BlockchainLedgerServiceTest` | CONC-001～003（斷言 `verify().valid()`） | 追加區塊先取鏈寫入鎖再讀鏈尾；鎖列缺失明確失敗 |
| AUDIT-001 | `AuditServiceTest` | CONC-003（失敗路徑寫稽核不再 500） | 稽核 detail 超過 512 字截斷 |
| TRACE-001 | `CodeTraceMapTest` | — | code-trace 對齊 |
| STORY-001 | `StoryCodeMapTest` | — | story-code.json（首頁「▼ 重點程式」展開，9 組全涵蓋）雙向對齊：頁面每個 data-ref／data-peek 都有說明；每筆說明都對得到頁面，且指向真實存在的類別／方法 |
| AUTH-001 | — | `AuthBolaIntegrationTest#loginJwt` | JWT 登入 |
| AUTH-002 | — | `AuthBolaIntegrationTest#bolaRejectsForeignDeposit` | BOLA 403 |
| LEDGER-001 | `DoubleEntryLedgerServiceTest` | — （成交／入金路徑由 ORDER-001、ACCOUNT-001 間接覆蓋） | 雙式記帳：依資產分組平衡後過帳 |
| LEDGER-002 | `DoubleEntryLedgerServiceTest` | — | 跨資產巧合、單一資產不平衡、列數不足、缺資產 → 整筆拒絕 |
| OUTBOX-001 | `OutboxRelayTest` | （成交／入金整合路徑寫入 outbox） | Outbox Relay |
| TRANSFER-001 | `MockChainGatewayTest`（CHAIN-MOCK-001／002） | `OnChainTransferIntegrationTest#transferFlow` | 鏈上入金＋轉帳＋帳本＋verify |
| TRANSFER-002 | — | `OnChainTransferIntegrationTest#bolaFromAccount` | 不可冒用他人 fromAccountId |
| CONC-001～003 | integration-only | `TradingConcurrencyIntegrationTest` | 見下方 §風險情境測試 |
| IDEM-001 | `IdempotencyServiceTest`（先佔 key 再執行；空 key 不佔） | `IdempotencyConcurrencyIntegrationTest#concurrentSameKeyOrder_createsSingleOrder` | 同 key 併發下單只一張 |
| IDEM-002 | integration-only | `IdempotencyConcurrencyIntegrationTest#concurrentSameKeyDeposit_creditsOnce` | 同 key 併發入金只一次 |
| SEC-001／002 | integration-only | `SecurityBoundaryIntegrationTest` | 401／BOLA 403 |

## 風險情境測試（EOS `testing.md` §風險情境測試）

情境參數在 `docs/test-data/{wallet,order,transfer}/`；每案自建專用使用者與專用交易對（`CONCA-USDT`、`CONCB-USDT`、`IDEMA-USDT`、`SECA-USDT`），不與其他案例的簿上單撮合。
併發案例用 `support/BlockChainFlows#runConcurrently`（`CountDownLatch` 起跑槍），經 MockMvc 走完整 Security＋Controller＋交易邊界，斷言查 DB 終態。

| 種類 | Case | 測試 | 驗證什麼 | Fixture |
|------|------|------|----------|---------|
| Concurrency | CONC-001 | `TradingConcurrencyIntegrationTest#concurrentBuys_neverOverFreeze` | 同一使用者 10 筆買單（各凍結 300）同時打 1000 USDT：恰 3 筆 201、其餘 400；frozen=900、available=100 不為負、balance 不變、掛單數＝成功數、分錄加總＝balance、鏈完整 | `wallet/CONC-001.json` |
| Concurrency | CONC-002 | `TradingConcurrencyIntegrationTest#concurrentBuyers_neverOverfillRestingSell` | 10 位買方各買 0.3 同時吃 1 張賣 1.0：全部 201；總成交＝1.0（不超賣）、賣單 FILLED、3 全成＋1 部分成交；資產守恆、每帳戶每資產分錄加總＝balance（雙式記帳平衡）、鏈完整 | `order/CONC-002.json` |
| Concurrency | CONC-003 | `TradingConcurrencyIntegrationTest#concurrentTransfers_neverOverspend` | 同一付款方 10 筆鏈上轉帳（各 30）同時打鏈上餘額 100：恰 3 筆 200、其餘 409；付款方 10／收款方 90、分錄加總＝鏈上餘額、鏈完整 | `transfer/CONC-003.json` |
| Idempotency | IDEM-001 | `IdempotencyConcurrencyIntegrationTest#concurrentSameKeyOrder_createsSingleOrder` | 同 key 8 執行緒同時下單：全部 201 同一 orderId；DB 只 1 張單、只凍結一次（循序重送另見 ORDER-002） | `order/IDEM-001.json` |
| Idempotency | IDEM-002 | `IdempotencyConcurrencyIntegrationTest#concurrentSameKeyDeposit_creditsOnce` | 同 key 8 執行緒同時入金 500：全部 200 同一結果；balance=500、只 1 筆入金分錄 | `wallet/IDEM-002.json` |
| Kafka | **N/A** | — | 無 `@KafkaListener`／事件消費；Outbox 只對外發布（`LoggingOutboxPublisher`），由 OUTBOX-001 覆蓋 | — |
| Security | AUTH-001 | `AuthBolaIntegrationTest#loginJwt` | 登入取得 Bearer JWT | — |
| Security | AUTH-002 | `AuthBolaIntegrationTest#bolaRejectsForeignDeposit` | BOLA：A 對 B 帳戶入金（Basic 與 JWT）→ 403；本人 200 | — |
| Security | TRANSFER-002 | `OnChainTransferIntegrationTest#bolaFromAccount` | BOLA：冒用他人 fromAccountId 轉帳 → 403 | — |
| Security | SEC-001 | `SecurityBoundaryIntegrationTest#unauthenticated_returns401` | 無憑證／Basic 密碼錯／偽造 Bearer → 401 | — |
| Security | SEC-002 | `SecurityBoundaryIntegrationTest#foreignResource_returns403` | BOLA：B 取消 A 的訂單、讀 A 的錢包、讀 A 的帳本 → 403；訂單仍 OPEN | — |
| Security | 角色不足 403 | **N/A** | 只有單一角色 USER，無角色限定端點；越權一律由 `AccountOwnershipGuard`（BOLA）擋 | — |

**這批測試抓到並修掉的真 bug**

| 症狀（修前） | 根因 | 修法 |
|--------------|------|------|
| CONC-001／002、IDEM-001／002 併發時部分請求 500（CONC-003 見下一列）：`Unique index ... ON BLOCKS(BLOCK_INDEX)`，整筆下單／入金／轉帳回滾 | `appendBlock` 先讀鏈尾再寫新塊，無鎖；兩個交易讀到同一個鏈尾、算出同一個 index | 新增 `chain_write_lock` 單列，`BlockchainLedgerService#lockChain`（`PESSIMISTIC_WRITE`＋lock timeout）；下單／取消／入金／鏈上入金／轉帳在交易開頭先取鎖（鎖順序：鏈鎖 → 錢包），`appendBlock` 也先取鎖；H2 URL `LOCK_TIMEOUT=10000` |
| CONC-003 轉帳失敗時回 500：`Value too long for column DETAIL`（訊息內含區塊唯一索引碰撞）；由程式推得此時 mock 合約已扣款、DB 卻回滾（合約與帳本分岔） | 失敗路徑把整段例外訊息（含 SQL）寫入 512 字的稽核欄；過帳撞區塊索引時合約那一步已經生效 | `AuditService` 截斷 detail；轉帳在鏈鎖內序列化，不再因區塊碰撞回滾；`MockChainGateway` 的 transfer／deposit 改 `synchronized`（讀－檢查－扣款原子化） |
| IDEM-001／002 同 key 併發（修掉區塊碰撞後仍紅）：8 個回應＝1 筆成功＋7 筆錯誤（存 key 撞唯一索引），而下單／入金早已在各自交易 commit，等於重複執行 | 「查 key → 做事 → 存 key」三個獨立交易，併發請求同時穿過「查 key」 | `IdempotencyService#execute`：同交易內先 `saveAndFlush` 佔 key（唯一索引），再執行、回填回應；Controller 撞索引（`DataIntegrityViolationException`）時回放先到者的回應；其餘唯一索引衝突由 `GlobalExceptionHandler` 回 409 |

## Runtime Smoke（真開埠）

| 步驟 | 指令 | 通過訊號 |
|------|------|----------|
| L0 | `.\docs\run-l0-smoke.ps1` | `ALL_L0_SMOKE_OK`（含 demo-entry／SVP） |
| L1 | `.\docs\run-smoke-l1.ps1` | API + UI automation=PASS |
| UI | `.\docs\run-ui-smoke.ps1`（新建可加 `-Headed`） | `ALL_UI_SMOKE_OK` |
| Release | `.\docs\run-release-gate.ps1`（bootRun UP；可 `-SkipCheck`） | `ALL_RELEASE_GATE_OK` |
| Runner 對齊 | `.\docs\verify-runner-served.ps1` | `ALL_RUNNER_SERVED_OK` |

**UI Smoke Runner（`/test/runner.html`）涵蓋：** 主劇情 ACCOUNT-001／WALLET-001／ORDER-001／CHAIN-001，接著風險情境：

| Case | Runner | 說明 |
|------|--------|------|
| CONC-001 | 可執行 | 專用帳戶 1000 USDT、`Promise.all` 10 筆買單（隨機 `CA…-USDT`）→ 恰 3 筆 201、frozen 900／available 100、USDT 分錄＝balance、鏈 valid |
| CONC-002 | 可執行 | 賣 1.0 @100（隨機 base）＋10 位買方同時各 0.3 → 回應 3 FILLED＋1 PARTIALLY_FILLED、`/api/trades` 成交總量 1.0、賣方 base 歸零（逐帳戶分錄守恆只在 Gradle） |
| CONC-003 | 可執行 | 鏈上入金 100、同時 10 筆轉帳 30 → 恰 3 筆 200、其餘 409、帳本 sender 10／receiver 90（直讀 mock 合約餘額只在 Gradle） |
| IDEM-001／002 | 可執行 | 同隨機 key 8 筆併發下單／入金 → 單一 orderId／walletId、只凍結／入金一次、無 5xx |
| SEC-001／002 | 可執行 | 401×3；BOLA 403×3、本人仍可讀與取消（請求帶 `X-Requested-With` 避免瀏覽器跳 Basic 登入框） |
| AUTH-001／002、TRANSFER-002 | 僅 Gradle | 列於 Runner 頁尾唯讀表（`static/test/risk-cases.json`，與本檔 §風險情境測試同步；Kafka N/A、角色不足 N/A 亦列） |

## 本機

```powershell
.\scripts\check.ps1
.\gradlew.bat bootRun
# 另開：.\docs\run-release-gate.ps1 -SkipCheck
```
