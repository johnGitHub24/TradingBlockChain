(() => {
  const $ = (id) => document.getElementById(id);
  const out = (id, data) => { $(id).textContent = typeof data === 'string' ? data : JSON.stringify(data, null, 2); };

  function authHeader() {
    const u = $('username').value.trim();
    const p = $('password').value;
    return 'Basic ' + btoa(`${u}:${p}`);
  }

  async function api(method, path, body, withAuth, idemKey) {
    const headers = { 'Content-Type': 'application/json' };
    if (withAuth) headers.Authorization = authHeader();
    if (idemKey) headers['Idempotency-Key'] = idemKey;
    const res = await fetch(path, {
      method,
      headers,
      body: body ? JSON.stringify(body) : undefined
    });
    const text = await res.text();
    let json;
    try { json = text ? JSON.parse(text) : null; } catch { json = { raw: text }; }
    if (!res.ok) throw Object.assign(new Error(res.statusText), { status: res.status, body: json });
    return json;
  }

  $('btn-create').onclick = async () => {
    try {
      const data = await api('POST', '/api/accounts', {
        username: $('username').value.trim(),
        password: $('password').value
      }, false);
      $('accountId').value = data.accountId;
      if ($('chainAccountId')) $('chainAccountId').value = data.accountId;
      if ($('fromAccountId')) $('fromAccountId').value = data.accountId;
      out('account-out', data);
    } catch (e) { out('account-out', e.body || e.message); }
  };

  $('btn-deposit').onclick = async () => {
    try {
      const data = await api('POST', '/api/wallets/deposit', {
        accountId: Number($('accountId').value),
        asset: $('asset').value,
        amount: Number($('amount').value)
      }, true, 'ui-dep-' + Date.now());
      out('wallet-out', data);
    } catch (e) { out('wallet-out', e.body || e.message); }
  };

  $('btn-order').onclick = async () => {
    try {
      const data = await api('POST', '/api/orders', {
        accountId: Number($('accountId').value),
        symbol: 'BTC-USDT',
        side: $('side').value,
        price: Number($('price').value),
        quantity: Number($('qty').value)
      }, true, 'ui-ord-' + Date.now());
      $('cancelId').value = data.orderId;
      out('order-out', data);
    } catch (e) { out('order-out', e.body || e.message); }
  };

  $('btn-cancel').onclick = async () => {
    try {
      const data = await api('DELETE', '/api/orders/' + $('cancelId').value, null, true);
      out('order-out', data);
    } catch (e) { out('order-out', e.body || e.message); }
  };

  $('btn-book').onclick = async () => {
    try { out('market-out', await api('GET', '/api/orderbook/BTC-USDT')); }
    catch (e) { out('market-out', e.body || e.message); }
  };
  $('btn-trades').onclick = async () => {
    try { out('market-out', await api('GET', '/api/trades/BTC-USDT')); }
    catch (e) { out('market-out', e.body || e.message); }
  };
  $('btn-ledger').onclick = async () => {
    try {
      out('market-out', await api('GET', '/api/ledger/' + $('accountId').value, null, true));
    } catch (e) { out('market-out', e.body || e.message); }
  };
  $('btn-verify').onclick = async () => {
    try { out('market-out', await api('GET', '/api/blockchain/verify')); }
    catch (e) { out('market-out', e.body || e.message); }
  };

  $('btn-chain-deposit').onclick = async () => {
    try {
      const accountId = Number($('chainAccountId').value || $('accountId').value);
      const data = await api('POST', '/api/chain/deposit', {
        accountId,
        amount: Number($('chainDepositAmount').value)
      }, true);
      if ($('fromAccountId') && !$('fromAccountId').value) $('fromAccountId').value = accountId;
      out('chain-out', data);
    } catch (e) { out('chain-out', e.body || e.message); }
  };

  $('btn-chain-transfer').onclick = async () => {
    try {
      const data = await api('POST', '/api/transfers', {
        fromAccountId: Number($('fromAccountId').value || $('accountId').value),
        toAccountId: Number($('toAccountId').value),
        amount: Number($('transferAmount').value)
      }, true);
      out('chain-out', data);
    } catch (e) { out('chain-out', e.body || e.message); }
  };
})();
