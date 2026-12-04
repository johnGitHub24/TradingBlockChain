# TradingBlockChain

金融交易撮合 × Hash Chain 帳本 × 風控 Demo（Spring Boot Modular Monolith）

| 項目 | 值 |
|------|-----|
| Port | **8099** |
| 驗證 | `.\scripts\check.ps1` |
| 啟動 | `.\gradlew.bat bootRun`（勿綠箭頭） |
| 首頁 | http://localhost:8099/ |

## 文件入口

| 文件 | 說明 |
|------|------|
| [TradingBlockChain-SPEC.md](TradingBlockChain-SPEC.md) | 權威規格 |
| [API規格書.md](API規格書.md) | REST 契約 |
| [docs/architecture.md](docs/architecture.md) | 架構 |
| [docs/testing.md](docs/testing.md) | Case／閘門 |
| [docs/資料庫設計.md](docs/資料庫設計.md) | Schema |
| [docs/驗證設計.md](docs/驗證設計.md) | Security／冪等 |
| [docs/codeGraphic.html](docs/codeGraphic.html) | 架構圖（非權威） |
| [docs/名詞小辭典.md](docs/名詞小辭典.md) | 專案名詞 |
| [docs/ER模型教學.md](docs/ER模型教學.md) | ER Model 教學（Mermaid erDiagram；互動版 [erModel.html](docs/erModel.html)） |
| 系統運作藍圖 `/blueprint/` | 主流程圖＋撮合流程＋Runtime 分層＋ER 簡圖（bootRun 後） |

## 快速 Demo

1. `.\scripts\check.ps1`
2. `.\gradlew.bat bootRun`
3. 瀏覽器開首頁 → 開戶 → 入金 USDT／BTC → 買賣撮合 →「驗證區塊鏈」
