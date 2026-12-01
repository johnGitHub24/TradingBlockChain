# TradingBlockChain API 規格書

Base：`http://localhost:8099`  
Auth：HTTP Basic（除註明公開）

## POST /api/accounts（公開）

```json
{ "username": "alice", "password": "secret12" }
```

→ `201` `{ "accountId", "userId", "username", "status" }`

## POST /api/auth/login（公開）

```json
{ "username": "alice", "password": "secret12" }
```

→ `200` `{ "accessToken", "tokenType":"Bearer", "username", "accountId" }`  
後續可 `Authorization: Bearer <token>`（亦可繼續用 HTTP Basic）。

BOLA：對他人 `accountId` 寫入／查帳本 → **403**。

## POST /api/wallets/deposit

Headers：`Authorization`、`Idempotency-Key`（可選）

```json
{ "accountId": 1, "asset": "USDT", "amount": 100000 }
```

## GET /api/wallets/{id}

→ `{ walletId, accountId, asset, balance, frozenBalance, available }`

## POST /api/orders

```json
{ "accountId": 1, "symbol": "BTC-USDT", "side": "BUY", "price": 50000, "quantity": 0.1 }
```

## DELETE /api/orders/{id}

取消並解凍剩餘。

## GET /api/orderbook/{symbol}（公開）

→ `{ symbol, bids:[{price,quantity}], asks:[{price,quantity}] }`

## GET /api/trades/{symbol}（公開）

## GET /api/ledger/{accountId}

## GET /api/blockchain/verify（公開）

→ `{ valid, blockCount, message }`
