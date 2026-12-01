# TradingBlockChain 架構

## 一句話

Modular Monolith：REST → Service → 撮合／風控／雙式帳本／Hash Chain；熱路徑在單一 JVM 交易邊界內完成。

## 模組

```
Controller ──► OrderService / DepositService / AccountService
                    │
        ┌───────────┼───────────────┐
        ▼           ▼               ▼
   RiskService  MatchingEngine  DoubleEntryLedgerService
        │           │               │
        ▼           ▼               ▼
     Wallet      Trade+Order    BlockchainLedgerService
```

## 撮合

- 限價單；對手方依 **價格優先、時間優先** 排序  
- 成交價＝ resting（簿上）價格  
- 部分成交更新 `filled_quantity`；取消解凍剩餘  
- 買價優於成交價時解凍差額  

## 帳本與鏈

- `ledger_entries`：同一 `reference_id` 借貸合計須為 0  
- 每次過帳／開戶／下單／取消追加 `blocks`（previousHash → currentHash＝SHA-256）  
- `GET /api/blockchain/verify` 重算整鏈  

## 一致性

- 錢包／委託 `@Version` 樂觀鎖  
- 下單→撮合→結算同一 `@Transactional`  
- `Idempotency-Key` 回放先前回應  

## PHASE 5（已落地最小集）

- **Outbox**：成交／入金同交易寫 `outbox_events`；`OutboxRelay` 定時發布至 `LoggingOutboxPublisher`（可換成 Kafka）  
- **訂單簿快取**：預設記憶體；`trading.redis.enabled=true` 或 `docker` profile 用 Redis  
- **Docker Compose**：PostgreSQL `:5433`＋Redis `:6380`  

## 非目標

公鏈共識、微服務拆分、正式 CI 強制閘（GHA 預設關）。
