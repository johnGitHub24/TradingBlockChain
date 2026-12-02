# TradingBlockChain 規格書（權威）

> 金融交易撮合 × 區塊鏈式帳本 × 交易風控 Demo（Modular Monolith）

## 1. 定位

模擬金融交易平台，整合：

1. **Trading Engine**：限價下單、訂單簿、價格－時間優先撮合、部分成交／取消  
2. **Blockchain Ledger**：雙式記帳＋ SHA-256 Hash Chain（教學鏈／稽核；非公鏈共識）  
3. **Risk Control**：餘額／名目檢查、掛單凍結  
4. **On-chain Transfer Bridge（PHASE 6）**：Spring Boot ↔ Solidity `SimpleWallet`（`contracts/`）；預設 `trading.chain.mode=mock`；可選本機 EVM（`web3`）  

V1 **不**強制本機跑 Anvil／Hardhat 才過 `check`；真節點為可選 Demo。

## 2. 技術組合（V1.0）

| 項目 | 選擇 |
|------|------|
| Language | Java 21 |
| Framework | Spring Boot 3.2 |
| DB | H2（本機／test）／PostgreSQL（docker profile） |
| Security | Spring Security HTTP Basic + BCrypt |
| 機密 | `.env`（`APP_JWT_SECRET`／`POSTGRES_PASSWORD`／選用 `CHAIN_PRIVATE_KEY`）；範本 `env.example`、`scripts/init-env.ps1`、`bootRun` 自動 `initEnv`；yml／compose 無字面密碼（EOS `security.md` §機密與 `.env` SOP；舊版入庫的預設值視同外洩，已移除） |
| Test | JUnit 5（unit + `@Tag("integration")`）；測試以 Gradle `environment` 注入假密鑰，不需 `.env` |
| Port | **8099** |
| Frontend | 同埠靜態 Demo |

## 3. API（契約摘要）

| Method | Endpoint | 說明 |
|--------|----------|------|
| POST | `/api/accounts` | 開戶（公開） |
| POST | `/api/wallets/deposit` | 入金（Basic + 可選 Idempotency-Key） |
| GET | `/api/wallets/{id}` | 查餘額 |
| POST | `/api/orders` | 下單 |
| DELETE | `/api/orders/{id}` | 取消 |
| GET | `/api/orderbook/{symbol}` | 訂單簿（公開） |
| GET | `/api/trades/{symbol}` | 成交（公開） |
| GET | `/api/ledger/{accountId}` | 帳本 |
| GET | `/api/blockchain/verify` | 鏈驗證（公開） |
| POST | `/api/chain/deposit` | 鏈上入金（對應合約 deposit；需認證＋BOLA） |
| POST | `/api/transfers` | 鏈上轉帳（授權帳戶→合約→帳本／Hash Chain） |
| GET | `/api/transfers/{transferId}` | 查轉帳單 |

詳見 [API規格書.md](API規格書.md)。`from` **不得**盲信客戶端 0x 字串；以 `fromAccountId`＋擁有權對照 `DemoAddressBook`。

## 4. 不變量

- 歷史 `ledger_entries`／`blocks` 不可任意改寫；更正只能追加  
- 每筆資產異動須借貸平衡（同一 `reference_id` 金額合計為 0）  
- 買單凍結 quote；賣單凍結 base；取消解凍剩餘  
- 成交、餘額、委託、帳本、區塊在同一交易邊界  
- 冪等鍵避免重複入金／重複下單扣款  

## 5. 里程碑對照

| Phase | V1 狀態 |
|-------|---------|
| 1 Account／Wallet／Deposit | ✅ |
| 2 Matching／Partial／Cancel | ✅ |
| 3 Double-entry＋Hash Chain | ✅ |
| 4 Idempotency／Locking／Audit／Security | ✅（Basic；JWT／OWASP 深測可續） |
| 5 Redis／Outbox／Docker Compose | ✅（Kafka 以 LoggingOutboxPublisher 模擬；真 Kafka 可換 Publisher） |
| 6 On-chain Transfer（Solidity＋Gateway） | ✅ mock 全綠；web3＝RPC 骨架＋`contracts/README.md`（Web3j 完整送簽可續） |

## 6. Demo-ready

- `.\scripts\check.ps1`  
- `.\gradlew.bat bootRun` → http://localhost:8099/  
- 有 UI：L0／L1／UI Smoke／Release Gate（見 `docs/testing.md`）
