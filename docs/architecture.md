# TradingBlockChain 架構

## 一句話

Modular Monolith：REST → Service → 撮合／風控／雙式帳本／Hash Chain；另橋接 **Smart Contract 轉帳**（mock 或本機 EVM）。

## 模組

```
Controller ──► OrderService / DepositService / AccountService / OnChainTransferService
                    │                                    │
        ┌───────────┼───────────────┐                    ▼
        ▼           ▼               ▼              ChainGateway
   RiskService  MatchingEngine  DoubleEntryLedgerService   │
        │           │               │              mock │ web3(RPC)
        ▼           ▼               ▼                    ▼
     Wallet      Trade+Order    BlockchainLedgerService  SimpleWallet.sol
```

## 鏈上轉帳六步

1. `POST /api/transfers`（認證＋ `fromAccountId` BOLA）  
2. 風控名目上限  
3. `ChainGateway.transfer`（對齊 Solidity 餘額規則）  
4. txHash／CONFIRMED（mock 立即確認）  
5. 雙式帳本借貸平衡  
6. Hash Chain 追加＋ Audit  

合約原始碼：`contracts/SimpleWallet.sol`。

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

- **鏈寫入鎖**（`chain_write_lock` 單列 `FOR UPDATE`）：所有會加區塊／動錢包的交易先取鎖，Hash Chain 不分叉、
  同帳戶併發下單依序凍結（CONC-001～003）  
- 錢包／委託 `@Version` 樂觀鎖（第二道防線）  
- 下單→撮合→結算同一 `@Transactional`  
- `Idempotency-Key`：同交易先佔 key（唯一索引）再執行；同 key 併發只執行一次並回放（IDEM-001／002）  

## PHASE 5（已落地最小集）

- **Outbox**：成交／入金同交易寫 `outbox_events`；`OutboxRelay` 定時發布至 `LoggingOutboxPublisher`（可換成 Kafka）  
- **訂單簿快取**：預設記憶體；`trading.redis.enabled=true` 或 `docker` profile 用 Redis  
- **Docker Compose**：PostgreSQL `:5433`＋Redis `:6380`  

## 非目標

公鏈共識、微服務拆分、正式 CI 強制閘（GHA 預設關）。
