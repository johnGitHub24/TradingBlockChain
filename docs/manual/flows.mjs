/**
 * 【職責】TradingBlockChain 操作手冊劇本（自動截圖＋紅框標註）。
 * 【概念】EOS 機制 5；真開埠後 .\docs\run-manual.ps1 重產。
 */

export const meta = {
  title: 'TradingBlockChain 操作手冊',
  subtitle: '開戶／入金／撮合／Hash Chain 驗證（自動截圖）',
  prereq: [
    { item: '網址', value: 'http://localhost:8099/', note: 'Gradle bootRun（勿對 *Application 綠箭頭）' },
    { item: '認證', value: 'HTTP Basic', note: '開戶後用同一帳密呼叫寫入 API' },
    { item: '驗證', value: 'check.ps1 + run-release-gate.ps1', note: '手冊本身不進 check' }
  ]
};

export const chapters = [
  { id: 'start', title: '開始：Demo 入口' },
  { id: 'trade', title: '開戶、入金與下單' },
  { id: 'chain', title: '帳本與鏈驗證' },
  { id: 'trace', title: 'Hover 呼叫鏈' }
];

export const outcomes = [
  { key: 'account', label: '帳戶已建立', step: 'create', tone: 'ok' },
  { key: 'chain', label: '鏈驗證 valid=true', step: 'verify', tone: 'ok' }
];

export const steps = [
  {
    id: 'overview',
    chapter: 'start',
    title: '首頁全貌：Demo 入口與交易面板',
    shot: 'full',
    async run({ ui }) {
      await ui.open();
    },
    callouts: [
      { sel: '[data-eos-demo-entry="true"]', text: 'Demo 入口：名詞小辭典／手冊／Runner／藍圖' },
      { sel: '[data-testid="nav-manual"]', text: '操作手冊（本截圖教學）' },
      { sel: '#eos-svp-mount', text: '系統檢測 Panel' },
      { sel: '[data-testid="btn-create"]', text: '建立帳戶' }
    ],
    purpose: '一頁看懂入口與撮合／帳本 Demo 操作區。',
    ops: ['開啟 http://localhost:8099/', '確認 health UP'],
    expect: '首頁載入；Demo 入口與四個面板可見。',
    cases: ['DASH-001'],
    api: 'GET /actuator/health',
    traceKey: null
  },
  {
    id: 'create',
    chapter: 'trade',
    title: '建立帳戶',
    shot: 'full',
    async run({ ui, state }) {
      state.account = await ui.createAccount();
    },
    callouts: [
      { sel: '[data-testid="btn-create"]', text: '建立帳戶 → POST /api/accounts' },
      { sel: '#account-out', text: '回應含 accountId／username' },
      { sel: '#accountId', text: 'AccountId 自動填入後續表單' }
    ],
    purpose: '註冊使用者並開交易帳戶，初始化 USDT／BTC 錢包。',
    ops: ['填 Username／Password', '按「建立帳戶」', '確認 accountId'],
    expect: (s) => `accountId=${s.account?.accountId ?? '?'}`,
    cases: ['ACCOUNT-001'],
    api: 'POST /api/accounts → 201',
    traceKey: 'action:createAccount'
  },
  {
    id: 'deposit',
    chapter: 'trade',
    title: '模擬入金 USDT',
    shot: 'full',
    async run({ ui, state }) {
      state.wallet = await ui.deposit('USDT', '100000');
    },
    callouts: [
      { sel: '[data-testid="btn-deposit"]', text: '入金（Basic + Idempotency-Key）' },
      { sel: '#wallet-out', text: '餘額／凍結／可用' }
    ],
    purpose: '入金更新錢包、雙式記帳並追加 Hash Chain 區塊。',
    ops: ['Asset 選 USDT', 'Amount 100000', '按入金'],
    expect: (s) => `available=${s.wallet?.available ?? '?'}`,
    cases: ['WALLET-001'],
    api: 'POST /api/wallets/deposit',
    traceKey: 'action:deposit'
  },
  {
    id: 'order',
    chapter: 'trade',
    title: '掛買單（可能待撮合）',
    shot: 'full',
    async run({ ui, state }) {
      state.order = await ui.placeOrder('BUY', '50000', '0.1');
    },
    callouts: [
      { sel: '[data-testid="btn-order"]', text: '下單 BTC-USDT' },
      { sel: '#order-out', text: '委託狀態 OPEN／FILLED…' }
    ],
    purpose: '風控凍結 quote 後掛單；有對手則價格－時間優先撮合。',
    ops: ['Side=BUY', 'Price／Qty 確認', '按下單'],
    expect: (s) => `orderId=${s.order?.orderId ?? '?'} status=${s.order?.status ?? '?'}`,
    cases: ['ORDER-001'],
    api: 'POST /api/orders',
    traceKey: 'action:placeOrder'
  },
  {
    id: 'verify',
    chapter: 'chain',
    title: '驗證 Hash Chain',
    shot: 'full',
    async run({ ui, state }) {
      state.chain = await ui.verifyChain();
    },
    callouts: [
      { sel: '[data-testid="btn-verify"]', text: '驗證區塊鏈' },
      { sel: '#market-out', text: 'valid／blockCount／message' }
    ],
    purpose: '重算每塊 SHA-256 與 previousHash 連結，證明紀錄未被竄改。',
    ops: ['按「驗證區塊鏈」', '確認 valid=true'],
    expect: (s) => `valid=${s.chain?.valid} blocks=${s.chain?.blockCount}`,
    cases: ['CHAIN-001'],
    api: 'GET /api/blockchain/verify',
    traceKey: 'action:verify'
  },
  {
    id: 'hover',
    chapter: 'trace',
    title: 'Hover：下單呼叫鏈',
    shot: 'full',
    keepScroll: true,
    async run({ ui }) {
      await ui.showTrace('action:placeOrder');
    },
    callouts: [
      { sel: '[data-trace="action:placeOrder"]', text: '滑過下單鈕' },
      { sel: '[data-testid="trace-tip-shot"]', text: 'tip：入口＋Controller→Service→Matching' }
    ],
    purpose: '前端即可查程式進入點，不必翻原始碼。',
    ops: ['滑鼠停在「下單」', '讀 tip 分層與中文'],
    expect: 'tip 可見且含程式進入點。',
    cases: ['TRACE-001'],
    api: '—（前端 code-trace.json）',
    traceKey: 'action:placeOrder'
  }
];
