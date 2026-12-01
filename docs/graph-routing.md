# Graph 路由（最小落地）

> **權威規則：** EngineeringOS `knowledge/agent-engineering.md` §3  
> **本檔定位：** 本專案節點／邊／狀態；**非**第二套規則。  
> **與 CodeGraphic 無關：** `docs/codeGraphic.html`＝架構教學圖，不是多 Agent 編排。

## 一句話

- **單 Agent：** 完工報告 `EOS-GRAPH`＝**N/A** 即合規。  
- **≥2 Agent：** Plan 寫清節點、寫入路徑、匯合點。  
- **狀態 SSOT：** 規格／Case、`git` 工作區、`check`、Smoke 終端訊號、完工報告。

---

## 兩入口 + 一編排（Pure 不破）

```text
┌─ Pure 核心（不動）────────────────────────┐
│  scripts/check.ps1 → gradlew check      │
└──────────────────┬────────────────────────┘
                   │ Release 串接（docs 層）
                   ▼
┌─ 延伸層 ─────────────────────────────────┐
│  docs/run-release-gate.ps1  ← 編排        │
│  docs/run-l0-smoke.ps1                    │
│  docs/run-smoke-l1.ps1                    │
└──────────────────┬────────────────────────┘
                   │ 可選：GHA workflow_dispatch
                   ▼
┌─ 可選遠端 ───────────────────────────────┐
│  job-check → job-smoke（分開 job）         │
└───────────────────────────────────────────┘
```

**Loop 對照：** `[Plan? Architecture]` → `[Work]` → `[Harness: check]` → `[CodeReviewer]` → `[Release Agent]` → 證據欄。

---

## Architecture Agent（Plan 可選 · 唯讀）

> **權威 prompt：** `EngineeringOS/eos-minimal/prompt/architecture-agent-v1.md`  
> **Loop ID：** `EOS-LOOP-PLAN`（不新開 ID）

| 項目 | 規則 |
|------|------|
| **進入** | 新模組／refactor／跨庫邊界；Scope 已描述 |
| **行為** | 唯讀；評估分層／邊界；Trading → `skills-packs/trading/` |
| **退出** | 決策草稿供人寫入 `docs/architecture.md`；**不**代替 Work |
| **單 Agent** | Plan 階段 Cursor Task；`EOS-GRAPH` 仍 **N/A** |

```text
❌ Architecture Agent 直接改 src/
❌ 無 Scope 就宣稱架構已定案
```

---

## 預設拓樸（單 Agent · :8094）

```mermaid
flowchart LR
  P[Plan] --> W[Work: TDD + Case]
  W --> H[Harness: check.ps1]
  H -->|紅| W
  H --> CR[CodeReviewer: 唯讀 diff]
  CR -->|Major>0| W
  CR --> RA[Release Agent: run-release-gate]
  RA -->|紅| W
  RA --> REP[完工報告]
```

| 節點 | 產物 | 通過條件 |
|------|------|----------|
| **Plan** | Scope、Case 是否受影響；可選 Architecture Agent | 人工／任務描述核准 |
| **Work** | 程式 + 成對測試 | 對應 Case 有改到 |
| **Harness** | `scripts/check.ps1` | `BUILD SUCCESSFUL` |
| **CodeReviewer** | Major/Minor 報告 | Major=0；prompt `code-reviewer-agent-v1.md` |
| **Release Agent** | `docs/run-release-gate.ps1` + 證據欄 | `ALL_RELEASE_GATE_OK`（或 `-SkipSmoke`）；prompt `release-agent-v1.md`；**不改 code** |
| **匯合** | `docs/work-completion-reports/` | 雙通道：檔案 + 對話面板 |

```powershell
.\scripts\check.ps1                    # Harness（Review 前置）
# check 綠 → CodeReviewer Task → Release Agent Task（見下方 prompt）
.\gradlew.bat bootRun                  # Release Agent 前置（L1）
.\docs\run-release-gate.ps1            # Release Agent 執行本腳本（或 -SkipCheck）
```

---

## CodeReviewer 節點（Harness 綠 → 唯讀審查）

> **權威 prompt：** `EngineeringOS/eos-minimal/prompt/code-reviewer-agent-v1.md`  
> **Loop ID：** `EOS-LOOP-REVIEW`（不新開 ID）

| 項目 | 規則 |
|------|------|
| **進入** | Plan Scope + diff + **check 已綠** |
| **行為** | 唯讀；依 `review-checklist.md`；只報有證據的 Major/Minor |
| **退出** | Major=0 → Release Agent；Major≥1 → 回 Work |
| **單 Agent** | check 綠後 Cursor Task 呼叫；`EOS-GRAPH` 仍 **N/A** |
| **多 Agent** | Work 匯合 → Harness → CodeReviewer → Release；禁止與 Work 並行寫檔 |

**Scope 驗證（Testing 邊界）：** diff 超出 Plan 列的 path/Case → Major（Scope creep）。T1～T4 觸發時須附 pair scan 或 Case 對照。

```text
❌ check 未綠就 CodeReview
❌ CodeReviewer 順手改 code（自審）
❌ Major 無 檔案:行號
```

---

## Release Agent 節點（腳本 + 證據欄 · 不改 code）

> **權威 prompt：** `EngineeringOS/eos-minimal/prompt/release-agent-v1.md`  
> **Loop ID：** `EOS-LOOP-RELEASE`

| 項目 | 規則 |
|------|------|
| **進入** | CodeReviewer Major=0（或人工 Review PASS）；L1 時 **bootRun UP** |
| **行為** | 跑 `run-release-gate.ps1`（及可選 `verify-runner-served.ps1`）；填證據欄 |
| **可寫** | 僅 `docs/work-completion-reports/` |
| **禁止寫** | `src/`、`src/test/`、測試、業務 code |
| **退出** | `ALL_RELEASE_GATE_OK`（或適當 `ALL_*_OK`）+ 雙通道完工 |
| **單 Agent** | Cursor Task；`EOS-GRAPH`＝**N/A** |

```text
❌ Release Agent 修 code
❌ bootRun 未起卻填 L1 證據
❌ 只寫報告、對話未貼同一份檢核
```

---

## 多 Agent（僅並行時）

```mermaid
flowchart TB
  P[Plan: 路由表] --> A[Agent A: src/]
  P --> B[Agent B: docs/ smoke]
  A --> M[匯合]
  B --> M
  M --> H[Harness: check]
  H --> CR[CodeReviewer]
  CR --> RA[Release Agent]
  RA --> REP[完工報告]
  H -->|紅| P
  CR -->|Major| P
  RA -->|紅| W
```

| 邊 | 規則 |
|----|------|
| A → M | 只寫 `src/`、`src/test/` |
| B → M | 只寫 `docs/`、`static/test/`；劇情對齊 Case ID |
| M → H | 匯合後 **先** `check` |
| H → CR | check 綠才進 CodeReviewer |
| CR → RA | Major=0；L1 時 bootRun UP |
| RA → REP | `ALL_RELEASE_GATE_OK` + 證據欄雙通道 |

---

## `EOS-GRAPH` 填法

| 情境 | 填法 |
|------|------|
| 單 Agent | `N/A — 見 docs/graph-routing.md` |
| ≥2 Agent | 列節點、目錄邊界、匯合點 |

## 延伸閱讀

- Demo-ready：`docs/testing.md`、EOS `demo-ready-guide.md`
- Graph 入門：EOS `graph-engineering-guide.md`
- Loop：`PLAYBOOK.md`
