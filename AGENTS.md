# TradingBlockChain — 專案規則（薄）

繼承：EngineeringOS eos-minimal @ **0.1.29**
公版：`EngineeringOS/eos-minimal/`
權威規格：[TradingBlockChain-SPEC.md](TradingBlockChain-SPEC.md)

## EOS 採用模式
- eos-adoption: demo-ready-full
- demo-presentation: on

## 與公版差異

- Backend port: **8099**
- Framework: Spring Boot 3.2 · Java 21 · JPA · Spring Security（HTTP Basic）
- optional-frontend: **yes**（同埠靜態）
- 驗證入口：`.\scripts\check.ps1`
- 本機 Demo：`bootRun` → http://localhost:8099/
- **機密＝`.env`：** `env.example`＋`scripts/init-env.ps1`；`bootRun` 自動 `initEnv`；yml／compose 無密碼預設（EOS `security.md` §機密與 `.env` SOP）
- **hover tip／操作手冊（必做）：** `code-trace.json`＋`.\docs\run-manual.ps1` → `/manual/`

## 本專案專屬

- Domain: 限價撮合 × 雙式記帳 × Hash Chain × 風控凍結／冪等
- Case：見 `docs/testing.md`

## 註解深度
- comment_verbosity: **detailed**

## Git Remote
- 帳號：`johnGitHub24`；一專案一 repo

## 回寫
→ `EngineeringOS/eos-minimal/feedback/SYNC_LOG.md`
