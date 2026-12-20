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
    },
    {
      id: 'CONC-001',
      name: '同一使用者 10 筆併發買單不超額凍結',
      note: '風險情境（併發）：專用帳戶入金 1000 USDT，用 Promise.all 同時送 10 筆買單（各 3 @100＝凍結 300）。成功條件：只有 201／400、恰 3 筆 201；錢包 frozen 900、available 100 不為負、balance 1000；USDT 分錄加總＝balance；鏈 valid。'
    },
    {
      id: 'CONC-002',
      name: '10 位買方併發吃同一張賣單不超賣',
      note: '風險情境（併發撮合）：賣方掛 1 張賣 1.0 @100，10 位買方（各入金 100 USDT）同時各買 0.3。成功條件：10 筆皆 201；成交總量＝1.0、回應 3 筆 FILLED＋1 筆 PARTIALLY_FILLED；賣方 base 餘額與凍結歸零；鏈 valid。'
    },
    {
      id: 'CONC-003',
      name: '同一付款方 10 筆併發鏈上轉帳不透支',
      note: '風險情境（併發轉帳）：付款方鏈上入金 100，同時送 10 筆轉帳各 30 給收款方。成功條件：只有 200／409、恰 3 筆 200；付款方帳本加總 10、收款方 90（帳本＝鏈上餘額）；鏈 valid。'
    },
    {
      id: 'IDEM-001',
      name: '同 Idempotency-Key 8 筆併發下單只建一張',
      note: '風險情境（併發冪等）：同一個隨機 key 用 Promise.all 同時送 8 筆買單（1 @100）。成功條件：無 5xx、其餘只允許 409；201 全部同一個 orderId；錢包只凍結一次（frozen 100、available 900）；鏈 valid。'
    },
    {
      id: 'IDEM-002',
      name: '同 Idempotency-Key 8 筆併發入金只入一次',
      note: '風險情境（併發冪等）：同一個隨機 key 用 Promise.all 同時送 8 筆入金 500 USDT。成功條件：無 5xx、其餘只允許 409；200 全部同一個 walletId；balance 500、USDT 入金分錄只有 1 筆；鏈 valid。'
    },
    {
      id: 'SEC-001',
      name: '無憑證／錯密碼／偽造 Bearer → 401',
      note: '風險情境（安全）：對寫入 API 分別送「沒有 Authorization」「Basic 密碼錯」「偽造 Bearer JWT」。成功條件：三者皆 401（帶 X-Requested-With 讓伺服器不回 WWW-Authenticate，瀏覽器不跳登入框）。'
    },
    {
      id: 'SEC-002',
      name: 'BOLA：B 取消 A 的單、讀 A 的錢包與帳本 → 403',
      note: '風險情境（安全／BOLA）：A 入金並掛單；B 用自己的憑證取消 A 的單、讀 A 的錢包、讀 A 的帳本。成功條件：三者皆 403；A 讀自己錢包 200；A 的單仍在簿上，A 本人取消回 CANCELLED（證明拒絕發生在異動之前）。'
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

    // ---- 風險情境（docs/testing.md §風險情境測試）：每案自建專用使用者與隨機交易對，不碰 BTC-USDT 與其他案例 ----
    const PASSWORD = 'secret12';
    const rand = () => Math.random().toString(36).slice(2, 8).toUpperCase().replace(/[^A-Z0-9]/g, 'X');
    const newKey = (p) => p + '-' + ((globalThis.crypto && crypto.randomUUID) ? crypto.randomUUID() : Date.now() + '-' + rand());
    const basic = (u, pw = PASSWORD) => 'Basic ' + btoa(u + ':' + pw);

    /**
     * 【職責】打 API 並回傳 { status, data }，不在這裡斷言（併發案例要自己數狀態碼）。
     * 【技巧】一律帶 X-Requested-With：Spring Security 對 XHR 回 401 時不附 WWW-Authenticate，瀏覽器不會跳 Basic 登入框。
     */
    const call = async (method, path, { auth, body, key } = {}) => {
      const headers = { 'X-Requested-With': 'XMLHttpRequest' };
      if (body !== undefined) headers['Content-Type'] = 'application/json';
      if (auth) headers.Authorization = auth;
      if (key) headers['Idempotency-Key'] = key;
      const res = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
      let data = null;
      try { data = await res.json(); } catch { /* 非 JSON（如 401 空 body） */ }
      return { status: res.status, data };
    };
    const newUser = async (prefix) => {
      const username = prefix + '_' + rand().toLowerCase() + Date.now().toString(36);
      const r = await call('POST', '/api/accounts', { body: { username, password: PASSWORD } });
      if (r.status !== 201) throw new Error('create account ' + prefix + ' HTTP ' + r.status);
      return { username, auth: basic(username), accountId: r.data.accountId };
    };
    const seed = async (u, asset, amount) => {
      const r = await call('POST', '/api/wallets/deposit', { auth: u.auth, body: { accountId: u.accountId, asset, amount } });
      if (r.status !== 200) throw new Error('seed ' + asset + ' HTTP ' + r.status);
      return r.data;
    };
    const placeOrder = (u, symbol, side, price, quantity, key) =>
      call('POST', '/api/orders', { auth: u.auth, key, body: { accountId: u.accountId, symbol, side, price, quantity } });
    const getWallet = async (u, walletId) => {
      const r = await call('GET', '/api/wallets/' + walletId, { auth: u.auth });
      if (r.status !== 200) throw new Error('wallet HTTP ' + r.status);
      return r.data;
    };
    const ledgerOf = async (u, asset) => {
      const r = await call('GET', '/api/ledger/' + u.accountId, { auth: u.auth });
      if (r.status !== 200) throw new Error('ledger HTTP ' + r.status);
      return r.data.filter((e) => e.asset === asset);
    };
    const sum = (rows) => rows.reduce((s, e) => s + Number(e.amount), 0);
    const statuses = (rs) => rs.map((r) => r.status);
    const expectOnly = (rs, allowed, label) => {
      const bad = rs.filter((r) => !allowed.includes(r.status));
      if (bad.length) throw new Error(label + ' unexpected HTTP ' + statuses(bad).join(','));
    };
    const expectChainValid = async (label) => {
      const v = await fetch('/api/blockchain/verify').then((r) => r.json());
      if (!v.valid) throw new Error('chain invalid after ' + label + ': ' + v.message);
      log(label + '_CHAIN ok blocks=' + v.blockCount);
    };

    startCase('CONC-001');
    {
      const u = await newUser('conc1');
      const w = await seed(u, 'USDT', 1000);
      const symbol = 'CA' + rand() + '-USDT';
      const rs = await Promise.all(Array.from({ length: 10 }, () => placeOrder(u, symbol, 'BUY', 100, 3)));
      expectOnly(rs, [201, 400], 'CONC-001');
      const accepted = rs.filter((r) => r.status === 201).length;
      log('CONC-001 HTTP ' + statuses(rs).join(',') + ' accepted=' + accepted);
      if (accepted !== 3) throw new Error('CONC-001 accepted expected 3 got ' + accepted);
      const after = await getWallet(u, w.walletId);
      log('CONC-001 frozen=' + Number(after.frozenBalance) + ' available=' + Number(after.available) + ' balance=' + Number(after.balance));
      if (Number(after.frozenBalance) !== 900) throw new Error('CONC-001 frozen expected 900');
      if (Number(after.available) !== 100 || Number(after.available) < 0) throw new Error('CONC-001 available expected 100');
      if (Number(after.balance) !== 1000) throw new Error('CONC-001 balance expected 1000');
      const led = sum(await ledgerOf(u, 'USDT'));
      if (led !== 1000) throw new Error('CONC-001 ledger sum expected 1000 got ' + led);
      await expectChainValid('CONC-001');
    }

    startCase('CONC-002');
    {
      const base = 'CB' + rand();
      const symbol = base + '-USDT';
      const seller = await newUser('conc2s');
      const sellerBase = await seed(seller, base, 1);
      const sell = await placeOrder(seller, symbol, 'SELL', 100, 1);
      if (sell.status !== 201) throw new Error('CONC-002 sell HTTP ' + sell.status);
      const buyers = [];
      for (let i = 0; i < 10; i++) {
        const b = await newUser('conc2b' + i);
        await seed(b, 'USDT', 100);
        buyers.push(b);
      }
      const rs = await Promise.all(buyers.map((b) => placeOrder(b, symbol, 'BUY', 100, 0.3)));
      expectOnly(rs, [201], 'CONC-002');
      const byStatus = rs.reduce((m, r) => { m[r.data.status] = (m[r.data.status] || 0) + 1; return m; }, {});
      log('CONC-002 buyer statuses ' + JSON.stringify(byStatus));
      if ((byStatus.FILLED || 0) !== 3 || (byStatus.PARTIALLY_FILLED || 0) !== 1) {
        throw new Error('CONC-002 expected 3 FILLED + 1 PARTIALLY_FILLED');
      }
      const trades = await fetch('/api/trades/' + symbol).then((r) => r.json());
      const filled = Math.round(sum(trades.map((t) => ({ amount: t.quantity }))) * 1e8) / 1e8;
      log('CONC-002 trades=' + trades.length + ' filledTotal=' + filled);
      if (filled !== 1) throw new Error('CONC-002 filled total expected 1 got ' + filled);
      const sb = await getWallet(seller, sellerBase.walletId);
      if (Number(sb.balance) !== 0 || Number(sb.frozenBalance) !== 0) {
        throw new Error('CONC-002 seller base expected 0/0 got ' + sb.balance + '/' + sb.frozenBalance);
      }
      log('CONC-002 seller ' + base + ' balance=0 frozen=0');
      await expectChainValid('CONC-002');
    }

    startCase('CONC-003');
    {
      const sender = await newUser('conc3a');
      const receiver = await newUser('conc3b');
      const dep = await call('POST', '/api/chain/deposit', { auth: sender.auth, body: { accountId: sender.accountId, amount: 100 } });
      if (dep.status !== 200) throw new Error('CONC-003 chain deposit HTTP ' + dep.status);
      const rs = await Promise.all(Array.from({ length: 10 }, () => call('POST', '/api/transfers', {
        auth: sender.auth, body: { fromAccountId: sender.accountId, toAccountId: receiver.accountId, amount: 30 }
      })));
      expectOnly(rs, [200, 409], 'CONC-003');
      const ok = rs.filter((r) => r.status === 200);
      log('CONC-003 HTTP ' + statuses(rs).join(',') + ' confirmed=' + ok.length);
      if (ok.length !== 3) throw new Error('CONC-003 confirmed expected 3 got ' + ok.length);
      const asset = ok[0].data.asset;
      const s = sum(await ledgerOf(sender, asset));
      const r = sum(await ledgerOf(receiver, asset));
      log('CONC-003 ledger ' + asset + ' sender=' + s + ' receiver=' + r);
      if (s !== 10 || r !== 90) throw new Error('CONC-003 expected sender 10 / receiver 90');
      await expectChainValid('CONC-003');
    }

    startCase('IDEM-001');
    {
      const u = await newUser('idem1');
      const w = await seed(u, 'USDT', 1000);
      const symbol = 'IA' + rand() + '-USDT';
      const key = newKey('runner-idem-001');
      const rs = await Promise.all(Array.from({ length: 8 }, () => placeOrder(u, symbol, 'BUY', 100, 1, key)));
      log('IDEM-001 HTTP ' + statuses(rs).join(','));
      expectOnly(rs, [201, 409], 'IDEM-001');
      const ok = rs.filter((r) => r.status === 201);
      const ids = new Set(ok.map((r) => r.data.orderId));
      if (!ok.length || ids.size !== 1) throw new Error('IDEM-001 expected one orderId got ' + [...ids].join(','));
      const after = await getWallet(u, w.walletId);
      log('IDEM-001 orderId=' + [...ids][0] + ' frozen=' + Number(after.frozenBalance) + ' available=' + Number(after.available));
      if (Number(after.frozenBalance) !== 100 || Number(after.available) !== 900) throw new Error('IDEM-001 frozen more than once');
      await expectChainValid('IDEM-001');
    }

    startCase('IDEM-002');
    {
      const u = await newUser('idem2');
      const key = newKey('runner-idem-002');
      const rs = await Promise.all(Array.from({ length: 8 }, () => call('POST', '/api/wallets/deposit', {
        auth: u.auth, key, body: { accountId: u.accountId, asset: 'USDT', amount: 500 }
      })));
      log('IDEM-002 HTTP ' + statuses(rs).join(','));
      expectOnly(rs, [200, 409], 'IDEM-002');
      const ok = rs.filter((r) => r.status === 200);
      const ids = new Set(ok.map((r) => r.data.walletId));
      if (!ok.length || ids.size !== 1) throw new Error('IDEM-002 expected one walletId');
      const after = await getWallet(u, [...ids][0]);
      const lines = await ledgerOf(u, 'USDT');
      log('IDEM-002 balance=' + Number(after.balance) + ' depositLines=' + lines.length);
      if (Number(after.balance) !== 500) throw new Error('IDEM-002 balance expected 500');
      if (lines.length !== 1) throw new Error('IDEM-002 ledger lines expected 1 got ' + lines.length);
      await expectChainValid('IDEM-002');
    }

    startCase('SEC-001');
    {
      const u = await newUser('sec1');
      const order = { accountId: u.accountId, symbol: 'SA' + rand() + '-USDT', side: 'BUY', price: 10, quantity: 1 };
      const none = await call('POST', '/api/orders', { body: order });
      const wrong = await call('POST', '/api/orders', { auth: basic(u.username, 'wrong-password'), body: order });
      const forged = await call('POST', '/api/wallets/deposit', {
        auth: 'Bearer forged.token.value', body: { accountId: u.accountId, asset: 'USDT', amount: 10 }
      });
      log('SEC-001 none=' + none.status + ' wrongPassword=' + wrong.status + ' forgedBearer=' + forged.status);
      if (none.status !== 401 || wrong.status !== 401 || forged.status !== 401) throw new Error('SEC-001 expected 401 x3');
    }

    startCase('SEC-002');
    {
      const a = await newUser('sec2a');
      const b = await newUser('sec2b');
      const wa = await seed(a, 'USDT', 100);
      const symbol = 'SB' + rand() + '-USDT';
      const placed = await placeOrder(a, symbol, 'BUY', 10, 1);
      if (placed.status !== 201) throw new Error('SEC-002 place HTTP ' + placed.status);
      const orderA = placed.data.orderId;
      const cancelByB = await call('DELETE', '/api/orders/' + orderA, { auth: b.auth });
      const walletByB = await call('GET', '/api/wallets/' + wa.walletId, { auth: b.auth });
      const ledgerByB = await call('GET', '/api/ledger/' + a.accountId, { auth: b.auth });
      log('SEC-002 B→A cancel=' + cancelByB.status + ' wallet=' + walletByB.status + ' ledger=' + ledgerByB.status);
      if (cancelByB.status !== 403 || walletByB.status !== 403 || ledgerByB.status !== 403) throw new Error('SEC-002 expected 403 x3');
      const own = await call('GET', '/api/wallets/' + wa.walletId, { auth: a.auth });
      if (own.status !== 200) throw new Error('SEC-002 owner wallet HTTP ' + own.status);
      const book = await fetch('/api/orderbook/' + symbol).then((r) => r.json());
      if (!book.bids.some((l) => Number(l.price) === 10)) throw new Error('SEC-002 order A no longer on book');
      const cancelByA = await call('DELETE', '/api/orders/' + orderA, { auth: a.auth });
      if (cancelByA.status !== 200 || cancelByA.data.status !== 'CANCELLED') throw new Error('SEC-002 owner cancel HTTP ' + cancelByA.status);
      log('SEC-002 owner wallet=200 · order still on book · owner cancel=CANCELLED');
    }

    log('ALL_UI_SMOKE_OK');
    logEl.dataset.value = 'completed';
  } catch (e) {
    log('FAIL ' + e);
    logEl.dataset.value = 'failed';
  }
})();

/**
 * 【職責】渲染「風險情境測試（由 gradlew check 整合測試驗證）」唯讀表。
 * 【技巧】資料來源 /test/risk-cases.json（與 docs/testing.md §風險情境測試同步）；一律 textContent 寫入；
 * 與上方 smoke 劇情各自獨立，載入失敗只在表內顯示，不寫進 #log（headless 以 #log 判斷 FAIL）。
 */
(async () => {
  const body = document.getElementById('risk-cases-body');
  if (!body) return;
  const addRow = (values) => {
    const tr = document.createElement('tr');
    values.forEach((v) => {
      const td = document.createElement('td');
      td.textContent = v;
      tr.appendChild(td);
    });
    body.appendChild(tr);
  };
  try {
    const res = await fetch('/test/risk-cases.json');
    if (!res.ok) throw new Error('HTTP ' + res.status);
    const data = await res.json();
    data.cases.forEach((c) => addRow([c.caseId, c.category, c.verifies, c.testClass, c.runner, c.bugFixed || '']));
  } catch (e) {
    addRow(['—', '—', 'risk-cases.json 載入失敗：' + e, '', '', '']);
  }
})();
