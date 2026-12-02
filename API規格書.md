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

## POST /api/chain/deposit（認證）

教學鏈上入金（對應 `SimpleWallet.deposit`；預設 mock）。

```json
{ "accountId": 1, "amount": 100 }
```

→ `200` `TransferResponse`（`status=CONFIRMED`，`chainMode=mock`）

## POST /api/transfers（認證）

```json
{ "fromAccountId": 1, "toAccountId": 2, "amount": 40 }
```

- **BOLA：** 登入者必須擁有 `fromAccountId`（不可冒用他人付款）。  
- 地址由 `DemoAddressBook` 對照，**不**接受客戶端任意 `from` 0x 字串。  
- 成功：合約／mock 轉帳 → 雙式帳本 → Hash Chain → `status=CONFIRMED`＋`txHash`。

## GET /api/transfers/{transferId}（認證）

查自己發起的轉帳單。
