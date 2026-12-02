# TradingBlockChain — 專案規則（薄）

繼承：EngineeringOS eos-minimal @ **0.1.29**
公版：`EngineeringOS/eos-minimal/`
權威規格：[TradingBlockChain-SPEC.md](TradingBlockChain-SPEC.md)

## EOS 採用模式
- eos-adoption: demo-ready-full
- demo-presentation: on # docs/eos-demo.profile.json

## 與公版差異

- Backend port: **8099**
- Framework: Spring Boot 3.2 · Java 21 · JPA · Spring Security（HTTP Basic）
- DB: H2（dev/test）／PostgreSQL（`docker` profile）
- Cache／Messaging：預設記憶體訂單簿快取；`trading.redis.enabled=true`／`docker` profile 接 Redis；Outbox＋LoggingPublisher（可換 Kafka）
- optional-frontend: **yes**（同埠靜態 `src/main/resources/static/`）
- 驗證入口：`.\scripts\check.ps1`（`gradlew check`＝unit + integration）
- 本機 Demo：IntelliJ／Gradle `bootRun`（**勿**對 `*Application` 綠箭頭）→ http://localhost:8099/
- IntelliJ：`.\scripts\fix-intellij-run.ps1` → Run 選 **TradingBlockChainApplication**／**bootRun (Gradle)**；詳見 [`docs/IntelliJ-IDE-啟動設定.md`](docs/IntelliJ-IDE-啟動設定.md)（權威 EOS `intellij-bootRun-portable.md`）
- **Demo-ready：** `bootRun` 後 `.\docs\run-release-gate.ps1`；UI Smoke `/test/runner.html`
- Docs standard：`knowledge/documentation.md`
- **機密＝`.env`：** `env.example`（進 git）＋`scripts/init-env.ps1`；`bootRun` 依賴 `initEnv` 自動產生；yml `${APP_JWT_SECRET}`／`${POSTGRES_PASSWORD}` 無預設；compose 同讀 `.env`；測試以 Gradle `environment` 注入假值（EOS `security.md` §機密與 `.env` SOP）

## 本專案專屬

- Domain: Trading Engine（限價撮合 Price-Time）＋ 雙式記帳＋ Hash Chain 帳本＋ 風控凍結＋ **鏈上轉帳橋接**（`SimpleWallet.sol`／`ChainGateway`）
- Case：ACCOUNT-001、WALLET-001、ORDER-001／002、MATCH-001、RISK-001、CHAIN-001、TRACE-001、TRANSFER-001／002（單元＋整合成對）
- 鏈：`trading.chain.mode=mock`（預設，進 check）；`web3`＋`contracts/README.md`（本機 Anvil／Hardhat 可選）
- **hover 呼叫鏈（必做）：** `static/code-trace.json`＋每鈕 `data-trace`（含鏈上入金／轉帳）；tip＝HTTP→Controller→Service→Chain
- **操作手冊（機制 5）：** `bootRun` 後 `.\docs\run-manual.ps1` → `/manual/`（含鏈橋＋hover 步）
- 架構：`docs/architecture.md`；DB：`docs/資料庫設計.md`；測試：`docs/testing.md`；驗證：`docs/驗證設計.md`
- API：[API規格書.md](API規格書.md)

## Entity／DTO 寫法原則

- **JPA Entity** → `class` + Lombok `@Getter`／`@Setter`／`@NoArgsConstructor(PROTECTED)`；**勿** record／`@Data`
- **DTO／API 回應** → Java `record`

## 註解深度
- comment_verbosity: **detailed**
- 權威：`EngineeringOS/eos-minimal/knowledge/comments.md` §0／§3b（eos-minimal @ 0.1.29）
- 結構：【職責】【技巧】【概念】；簡單 getter 可併入類別說明

## Git Remote
- 帳號：`johnGitHub24`；一專案一 repo
- 規範：`EngineeringOS/eos-minimal/knowledge/專案上船-GitHub.md`

## 回寫
問題與公版改善建議 → `EngineeringOS/eos-minimal/feedback/SYNC_LOG.md`
