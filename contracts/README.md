# SimpleWallet（Solidity）

教學合約，對應 Backend `POST /api/transfers` 與 `ChainGateway`。

## 本機節點（可選 · 不進 check）

```bash
# Foundry
forge build
anvil

# 另開終端部署（示例）
forge create SimpleWallet --rpc-url http://127.0.0.1:8545 --private-key <anvil-key>
```

或 Hardhat：`npx hardhat node` 後 deploy。

## 接到 Spring Boot

`application.yml`：

```yaml
trading:
  chain:
    mode: web3          # 預設 mock（check／本機無節點）
    rpc-url: http://127.0.0.1:8545
    contract-address: "0x..."
    # Demo 私鑰僅本機；正式用 KMS／託管
    private-key: "0x..."
```

## 與後端流程

1. API 驗證使用者／權限／風控（**不**盲信 body 的 from）  
2. `ChainGateway.transfer` → 合約 `transfer`（from＝簽章帳戶）  
3. 取得 txHash → 等確認（mock 立即 CONFIRMED）  
4. 雙式帳本＋ Hash Chain＋ Audit  

權威規格：根目錄 `TradingBlockChain-SPEC.md` §鏈上轉帳。
