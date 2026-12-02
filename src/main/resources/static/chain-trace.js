/**
 * 【職責】TradingBlockChain hover 呼叫鏈（對齊 TradingProtection／EOS 機制 4）。
 * 【技巧】讀 /code-trace.json；委派 mouseover 到 [data-trace]；tip 固定定位＋可捲。
 * 【概念】一鈕一 data-trace；tip＝入口徽章＋入口中文＋分層 Class.method＋每格中文。
 */
(() => {
  const tip = document.getElementById('trace-tip');
  let hideTimer = null;
  let currentEl = null;
  let glossary = { entries: {}, methods: {} };
  let traces = {};

  const ACTION_TRACE_KEYS = [
    'action:createAccount', 'action:deposit', 'action:placeOrder', 'action:cancelOrder',
    'action:orderBook', 'action:trades', 'action:ledger', 'action:verify',
    'action:chainTransfer', 'action:chainDeposit'
  ];

  function entryKey(entry) {
    if (!entry || entry.kind === 'NONE') return null;
    if (entry.kind === 'HTTP') return `${entry.method} ${entry.path}`;
    return `${entry.kind} ${entry.path || entry.topic || ''}`;
  }

  function layerOf(ref) {
    if (ref.includes('.controller.')) return 'Controller';
    if (ref.includes('.matching.')) return 'Matching';
    if (ref.includes('.chain.')) return 'Chain';
    if (ref.includes('.service.')) return 'Service';
    return 'Domain';
  }

  function formatRef(ref) {
    const hash = ref.indexOf('#');
    if (hash < 0) return { ref, label: ref, layer: 'Domain' };
    const cls = ref.slice(ref.lastIndexOf('.') + 1, hash);
    const method = ref.slice(hash + 1);
    return { ref, label: `${cls}.${method}`, layer: layerOf(ref) };
  }

  function buildTrace(map, key, dict) {
    const t = map[key];
    if (!t) return null;
    const e = t.entry || { kind: 'NONE' };
    let entryLabel = '目前沒有程式路徑';
    if (e.kind === 'HTTP') entryLabel = `${e.method} ${e.path}`;
    else if (e.kind === 'KAFKA') entryLabel = `topic ${e.topic}`;
    const ek = entryKey(e);
    return {
      key,
      kind: e.kind || 'NONE',
      kindZh: e.kind === 'HTTP' ? 'HTTP' : (e.kind || ''),
      entry: entryLabel,
      entryZh: (dict.entries && ek && dict.entries[ek]) || '',
      zh: t.zh || '',
      steps: (t.chain || []).map((ref) => {
        const f = formatRef(ref);
        return { ...f, zh: (dict.methods && dict.methods[ref]) || '' };
      })
    };
  }

  function esc(s) {
    return String(s ?? '')
      .replace(/&/g, '&amp;').replace(/</g, '&lt;')
      .replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }

  function renderTipHtml(model) {
    const steps = (model.steps || []).map((s) =>
      `<li title="${esc(s.ref)}">
        <span class="trace-layer layer-${esc(s.layer)}">${esc(s.layer)}</span>
        <span class="trace-step"><code>${esc(s.label)}</code>${
          s.zh ? `<small class="trace-step-zh">${esc(s.zh)}</small>` : ''
        }</span>
      </li>`
    ).join('');
    return `<div class="trace-tip-title">程式進入點 · <code>${esc(model.key)}</code></div>
      <div class="trace-head">
        <span class="trace-kind kind-${esc(model.kind)}">${esc(model.kindZh)}</span>
        <code>${esc(model.entry)}</code>
      </div>
      ${model.entryZh ? `<div class="trace-entry-zh">${esc(model.entryZh)}</div>` : ''}
      <ol class="trace-chain">${steps}</ol>
      <div class="trace-zh">${esc(model.zh)}</div>`;
  }

  function cancelHide() {
    if (hideTimer) clearTimeout(hideTimer);
    hideTimer = null;
  }

  function hideTip() {
    cancelHide();
    hideTimer = setTimeout(() => {
      if (tip) tip.hidden = true;
      tip?.removeAttribute('data-trace-key');
      document.querySelectorAll('[data-trace].is-hot').forEach((n) => n.classList.remove('is-hot'));
      currentEl = null;
    }, 150);
  }

  function showTipFor(el) {
    if (!tip) return;
    const model = buildTrace(traces, el.getAttribute('data-trace'), glossary);
    if (!model) return;
    cancelHide();
    tip.innerHTML = renderTipHtml(model);
    tip.setAttribute('data-trace-key', model.key);
    tip.hidden = false;
    document.querySelectorAll('[data-trace].is-hot').forEach((n) => n.classList.remove('is-hot'));
    el.classList.add('is-hot');
    currentEl = el;

    const r = el.getBoundingClientRect();
    const width = Math.min(440, window.innerWidth - 16);
    tip.style.width = width + 'px';
    tip.classList.remove('above');
    tip.style.left = Math.max(8, Math.min(r.left, window.innerWidth - width - 8)) + 'px';
    tip.style.top = (r.bottom + 6) + 'px';
    tip.style.maxHeight = '';
    requestAnimationFrame(() => {
      const h = tip.offsetHeight || 0;
      const above = r.bottom + h > window.innerHeight - 8 && r.top > h + 14;
      if (above) {
        tip.classList.add('above');
        tip.style.top = (r.top - 6) + 'px';
        tip.style.maxHeight = Math.max(120, r.top - 14) + 'px';
      } else {
        tip.style.maxHeight = Math.max(120, window.innerHeight - r.bottom - 14) + 'px';
      }
    });
  }

  fetch('/code-trace.json', { cache: 'no-store' }).then((r) => r.json()).then((data) => {
    traces = data.traces || {};
    glossary = { entries: data.entries || {}, methods: data.methods || {} };
    document.documentElement.dataset.traceReady = 'true';
    const onPage = [...document.querySelectorAll('[data-trace]')].map((el) => el.getAttribute('data-trace'));
    const missing = ACTION_TRACE_KEYS.filter((k) => !onPage.includes(k));
    if (missing.length) console.warn('[code-trace] 畫面缺 data-trace:', missing);
  }).catch((err) => console.warn('[code-trace] load failed', err));

  document.addEventListener('mouseover', (ev) => {
    const el = ev.target.closest?.('[data-trace]');
    if (!el) return;
    if (el !== currentEl) showTipFor(el);
    else cancelHide();
  });
  document.addEventListener('mouseout', (ev) => {
    const el = ev.target.closest?.('[data-trace]');
    if (!el || el !== currentEl) return;
    if (el.contains(ev.relatedTarget)) return;
    hideTip();
  });
  tip?.addEventListener('mouseenter', cancelHide);
  tip?.addEventListener('mouseleave', hideTip);
  window.addEventListener('scroll', (e) => {
    if (tip && tip.contains(e.target)) return;
    if (tip) tip.hidden = true;
    currentEl = null;
  }, true);

  window.ChainTrace = {
    buildTrace,
    entryKey,
    expectedTraceKeys: () => ACTION_TRACE_KEYS.slice(),
    traces: () => traces
  };
})();
