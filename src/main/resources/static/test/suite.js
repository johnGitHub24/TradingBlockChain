(async () => {
  const logEl = document.getElementById('log');
  const log = (m) => { logEl.textContent += '\n' + m; };
  try {
    logEl.textContent = 'ready';
    const health = await fetch('/actuator/health').then(r => r.json());
    log('HEALTH ' + health.status);
    if (health.status !== 'UP') throw new Error('health not UP');

    const verify = await fetch('/api/blockchain/verify').then(r => r.json());
    log('CHAIN valid=' + verify.valid + ' blocks=' + verify.blockCount);

    const user = 'smoke_' + Date.now();
    const accRes = await fetch('/api/accounts', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: user, password: 'secret12' })
    });
    if (!accRes.ok) throw new Error('account ' + accRes.status);
    const acc = await accRes.json();
    log('ACCOUNT ' + acc.accountId);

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

    log('ALL_UI_SMOKE_OK');
    logEl.dataset.value = 'completed';
  } catch (e) {
    log('FAIL ' + e);
    logEl.dataset.value = 'failed';
  }
})();
