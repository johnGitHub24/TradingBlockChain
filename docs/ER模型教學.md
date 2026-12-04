# TradingBlockChain ER Model 教學（Mermaid）

> **一句話：** 用 Mermaid `erDiagram` 把本倉 11 張表畫成一張圖，並教你怎麼讀、怎麼改、怎麼驗證圖沒有過期。  
> **權威：** [資料庫設計.md](資料庫設計.md)＋ `com.trading.blockchain.domain` Entity；本檔與 [erModel.html](erModel.html) 為 **VIEW（非權威）**，不一致時以權威為準。  
> **互動版：** 啟動後 http://localhost:8099/docs/erModel.html（4 個 Tab：總圖／怎麼讀／API 寫哪些表／鍵與約束）

---

## 1. 為什麼要畫 ER 圖

| 問題 | ER 圖回答 |
|------|-----------|
| 一次下單會動到哪些表？ | 看線與 §4「API 寫哪些表」 |
| 為什麼 `wallets` 要有 `version`？ | §5 樂觀鎖：併發掛單時避免超賣 |
| 為什麼改歷史 ledger 不行？ | `ledger_entries`／`blocks` 只新增；改了 Hash Chain 驗證會失敗 |

---

## 2. 本倉 ER 總圖

```mermaid
erDiagram
  users ||--o| accounts : "開戶 1:1"
  accounts ||--o{ wallets : "每種資產一個錢包"
  accounts ||--o{ orders : "下單"
  orders ||--o{ trades : "buy_order_id"
  orders ||--o{ trades : "sell_order_id"
  accounts ||--o{ ledger_entries : "資金異動"
  accounts ||--o{ on_chain_transfers : "鏈上轉出／轉入"
  accounts ||--o{ audit_logs : "actor_id"
  blocks ||--o| blocks : "previous_hash 串鏈"
```

欄位級完整圖在 [erModel.html](erModel.html)（含 PK／FK／UK 與註解）。

**注意：** Entity 以 `Long` 欄位表達關聯，**沒有** JPA `@ManyToOne`；圖中連線是**邏輯關聯**，資料一致性由 Service（`@Transactional`）保證，不是資料庫外鍵。

---

## 3. 怎麼讀 Mermaid erDiagram

語法：`實體A <左基數>--<右基數> 實體B : "標籤"`

| 符號 | 意思 | 本倉例子 |
|------|------|----------|
| `\|\|` | 恰好一個 | 每個 wallet 一定屬於一個帳戶 |
| `\|o` ／ `o\|` | 零或一個 | `users \|\|--o\| accounts`：使用者可能尚未開戶 |
| `o{` ／ `}o` | 零或多個 | 新帳戶可能還沒有錢包／訂單 |
| `\|{` ／ `}\|` | 一或多個 | 本倉未使用 |

- `--` 實線＝識別關聯；`..` 虛線＝非識別關聯  
- 欄位：`型別 名稱 PK|FK|UK "註解"`，多鍵用逗號 `PK, FK`  
- 口訣：先看**靠近實體那一端**的符號，`||--o{` 讀作「左 1 對 右 0..N」

---

## 4. API 寫哪些表

| API | 寫入的表 | 說明 |
|-----|----------|------|
| `POST /api/accounts` | users、accounts、blocks、audit_logs | 開戶＋`OPEN_ACCOUNT` 區塊 |
| `POST /api/wallets/deposit` | wallets、ledger_entries、blocks、audit_logs、outbox_events | 金庫（account_id=0）對該帳戶雙式記帳 |
| `POST /api/orders` | wallets（凍結）、orders、blocks、audit_logs；成交再寫 trades、ledger_entries、outbox_events | 風控→凍結→撮合 |
| `GET /api/blockchain/verify` | （只讀）blocks | 重算整條 Hash Chain |
| 帶 `Idempotency-Key` 的寫入 | idempotency_keys | 重送回放同一回應 |

```mermaid
flowchart LR
  A["POST /api/accounts"] --> T1[("users · accounts")]
  D["POST /api/wallets/deposit"] --> TW[("wallets")]
  D --> TL[("ledger_entries")]
  O["POST /api/orders"] --> TW
  O --> TOR[("orders")]
  O -- 成交 --> TT[("trades")]
  A & D & O --> TB[("blocks")]
```

---

## 5. 鍵與約束

| 約束 | 表 | 作用 |
|------|----|------|
| UK `username` | users | 帳號不重複 |
| UK `user_id` | accounts | 1 使用者 1 交易帳戶 |
| UK `(account_id, asset)` | wallets | 同帳戶同資產一個錢包 |
| UK `block_index` | blocks | 鏈不分岔 |
| UK `request_key` | idempotency_keys | 冪等 |
| `@Version` | accounts／wallets／orders／on_chain_transfers | 樂觀鎖，併發衝突後者失敗 |
| `decimal(24,8)` | 金額欄位 | 不用 double |

---

## 6. 維護 SOP（防漂移）

1. 改 Entity／schema → **同步改** `資料庫設計.md` → 再改 `erModel.html` 與本檔 §2。  
2. 新增表：總圖加實體＋連線；§4 補「哪支 API 會寫它」。  
3. 靜態頁同步：`docs/erModel.html` → `src/main/resources/static/docs/erModel.html`（`.\gradlew.bat processResources` 後**重啟 bootRun**）。  
4. 驗證：`.\scripts\check.ps1` 綠 → `bootRun` → 開 `/docs/erModel.html` 四個 Tab 皆有圖（無 `translate(NaN)`、無 Mermaid 語法錯誤）。

---

## 相關

- [資料庫設計.md](資料庫設計.md) · [architecture.md](architecture.md) · [codeGraphic.html](codeGraphic.html) · [名詞小辭典.md](名詞小辭典.md)
- 公版規則：EngineeringOS `knowledge/new-project-docs-matrix.md` §完整性 **C9（藍圖流程圖）／C10（ER Model 教學）**
