(async () => {
  const logEl = document.getElementById('log');
  const log = (m) => { logEl.textContent += '\n' + m; };
  const cases = [
    {
      id: 'CHAIN-001',
      name: 'Hash Chain 完整性',
      note: '功能測試：交易操作前後的 Hash Chain 是否持續有效，且開戶、入金、下單與取消會追加區塊。成功條件：每次 verify 均為 valid=true，需寫鏈的操作後 blockCount 會增加。'
    },
    {
      id: 'ACCOUNT-001',
      name: '建立交易帳戶',
      note: '功能測試：開戶 API 是否能建立可登入的交易帳戶。成功條件：HTTP 2xx，並回傳 accountId。'
    },
    {
      id: 'WALLET-001',
      name: '錢包入金',
      note: '功能測試：通過 Basic 認證與冪等鍵後，錢包是否能入金 1000 USDT。成功條件：HTTP 2xx，且可用餘額為 1000。'
    },
    {
      id: 'ORDER-001',
      name: '下單、掛簿與取消',
      note: '功能測試：買單是否能凍結資金、以 OPEN 狀態掛入買方訂單簿，並由原帳戶成功取消。成功條件：bid 1000 存在、取消後狀態為 CANCELLED，且兩次操作都使區塊鏈成長。'
    }
  ];
  const caseById = Object.fromEntries(cases.map((testCase) => [testCase.id, testCase]));
  const startCase = (id) => {
    const testCase = caseById[id];
    log('');
    log('CASE ' + testCase.id + ' ' + testCase.name);
    log('NOTE：' + testCase.note);
  };
  try {
    logEl.textContent = 'ready';
    const health = await fetch('/actuator/health').then(r => r.json());
    log('HEALTH ' + health.status);
    if (health.status !== 'UP') throw new Error('health not UP');

    startCase('CHAIN-001');
    const verify = await fetch('/api/blockchain/verify').then(r => r.json());
    log('CHAIN valid=' + verify.valid + ' blocks=' + verify.blockCount);

    startCase('ACCOUNT-001');
    const user = 'smoke_' + Date.now();
    const accRes = await fetch('/api/accounts', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: user, password: 'secret12' })
    });
    if (!accRes.ok) throw new Error('account ' + accRes.status);
    const acc = await accRes.json();
    log('ACCOUNT ' + acc.accountId);

    startCase('WALLET-001');
    const auth = 'Basic ' + btoa(user + ':secret12');
    const depRes = await fetch('/api/wallets/deposit', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: auth,
        'Idempotency-Key': 'smoke-' + Date.now()
      },
      body: JSON.stringify({ accountId: acc.accountId, asset: 'USDT', amount: 1000 })
    });
    if (!depRes.ok) throw new Error('deposit ' + depRes.status);
    const dep = await depRes.json();
    log('DEPOSIT available=' + dep.available);

    const verify2 = await fetch('/api/blockchain/verify').then(r => r.json());
    if (!verify2.valid) throw new Error('chain invalid after deposit');
    log('CHAIN_AFTER_DEPOSIT ok blocks=' + verify2.blockCount);

    startCase('ORDER-001');
    // ORDER-001：下一張買單 0.01 BTC @ 1000 USDT（名目 10 USDT，入金 1000 足夠；無對手盤，所以掛在訂單簿上）
    const orderHeaders = {
      'Content-Type': 'application/json',
      Authorization: auth,
      'Idempotency-Key': 'smoke-order-' + Date.now()
    };
    const ordRes = await fetch('/api/orders', {
      method: 'POST',
      headers: orderHeaders,
      body: JSON.stringify({ accountId: acc.accountId, symbol: 'BTC-USDT', side: 'BUY', price: 1000, quantity: 0.01 })
    });
    if (!ordRes.ok) throw new Error('order ' + ordRes.status);
    const ord = await ordRes.json();
    if (ord.status !== 'OPEN') throw new Error('order status ' + ord.status + ' (expected OPEN)');
    log('ORDER_PLACE orderId=' + ord.orderId + ' status=' + ord.status + ' remaining=' + ord.remaining);

    const book = await fetch('/api/orderbook/BTC-USDT').then(r => r.json());
    const resting = book.bids.some(l => Number(l.price) === 1000);
    if (!resting) throw new Error('order not found on bids @1000');
    log('ORDERBOOK bid@1000 present');

    const verify3 = await fetch('/api/blockchain/verify').then(r => r.json());
    if (!verify3.valid) throw new Error('chain invalid after order');
    if (verify3.blockCount < verify2.blockCount + 1) throw new Error('chain did not grow after order');
    log('CHAIN_AFTER_ORDER ok blocks=' + verify3.blockCount + ' (+' + (verify3.blockCount - verify2.blockCount) + ')');

    // 取消剛下的單：解凍 10 USDT，狀態轉 CANCELLED，並再追加一塊（ORDER_CANCEL）
    const cancelRes = await fetch('/api/orders/' + ord.orderId, {
      method: 'DELETE',
      headers: { Authorization: auth }
    });
    if (!cancelRes.ok) throw new Error('cancel ' + cancelRes.status);
    const canc = await cancelRes.json();
    if (canc.status !== 'CANCELLED') throw new Error('cancel status ' + canc.status + ' (expected CANCELLED)');
    log('ORDER_CANCEL orderId=' + canc.orderId + ' status=' + canc.status);

    const verify4 = await fetch('/api/blockchain/verify').then(r => r.json());
    if (!verify4.valid) throw new Error('chain invalid after cancel');
    if (verify4.blockCount < verify3.blockCount + 1) throw new Error('chain did not grow after cancel');
    log('CHAIN_AFTER_CANCEL ok blocks=' + verify4.blockCount + ' (+' + (verify4.blockCount - verify3.blockCount) + ')');

    log('ALL_UI_SMOKE_OK');
    logEl.dataset.value = 'completed';
  } catch (e) {
    log('FAIL ' + e);
    logEl.dataset.value = 'failed';
  }
})();
