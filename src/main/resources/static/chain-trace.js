(() => {
  const tip = document.getElementById('trace-tip');
  let hideTimer = null;
  let glossary = { entries: {}, methods: {} };
  let traces = {};

  function entryKey(entry) {
    if (!entry || entry.kind === 'NONE') return null;
    if (entry.kind === 'HTTP') return `${entry.method} ${entry.path}`;
    return `${entry.kind} ${entry.path || entry.topic || ''}`;
  }

  function layerOf(ref) {
    if (ref.includes('.controller.')) return 'Controller';
    if (ref.includes('.matching.')) return 'Matching';
    if (ref.includes('.service.')) return 'Service';
    return 'Other';
  }

  function formatRef(ref) {
    const i = ref.lastIndexOf('.');
    const hash = ref.indexOf('#');
    if (hash < 0) return ref;
    const cls = ref.slice(i + 1, hash);
    const method = ref.slice(hash + 1);
    return `${cls}.${method}`;
  }

  function buildTrace(map, key, dict) {
    const t = map[key];
    if (!t) return null;
    const ek = entryKey(t.entry);
    return {
      key,
      entry: t.entry,
      entryZh: (dict.entries && ek && dict.entries[ek]) || '',
      zh: t.zh || '',
      steps: (t.chain || []).map(ref => ({
        ref,
        label: formatRef(ref),
        layer: layerOf(ref),
        zh: (dict.methods && dict.methods[ref]) || ''
      }))
    };
  }

  function showTip(ev, key) {
    const built = buildTrace(traces, key, glossary);
    if (!built || !tip) return;
    const badge = built.entry
      ? `<span class="badge">${built.entry.kind} ${built.entry.method || ''} ${built.entry.path || ''}</span>`
      : '';
    tip.innerHTML = `
      <div><strong>程式進入點 · ${built.key}</strong></div>
      <div>${badge}</div>
      <div>${built.entryZh}</div>
      <ol>${built.steps.map(s =>
        `<li><b>${s.layer}</b> ${s.label}<br/><span style="color:#9aa7b8">${s.zh}</span></li>`).join('')}</ol>
      <div style="margin-top:.5rem;color:#9aa7b8">${built.zh}</div>`;
    tip.hidden = false;
    tip.dataset.traceKey = key;
    const x = Math.min(ev.clientX + 12, window.innerWidth - 440);
    const y = Math.min(ev.clientY + 12, window.innerHeight - 80);
    tip.style.left = x + 'px';
    tip.style.top = y + 'px';
  }

  function scheduleHide() {
    hideTimer = setTimeout(() => { tip.hidden = true; }, 150);
  }

  fetch('/code-trace.json').then(r => r.json()).then(data => {
    traces = data.traces || {};
    glossary = { entries: data.entries || {}, methods: data.methods || {} };
    document.documentElement.dataset.traceReady = 'true';
  });

  document.addEventListener('mouseover', (ev) => {
    const el = ev.target.closest('[data-trace]');
    if (!el) return;
    clearTimeout(hideTimer);
    showTip(ev, el.getAttribute('data-trace'));
  });
  document.addEventListener('mouseout', (ev) => {
    if (ev.target.closest('[data-trace]') || ev.target.closest('#trace-tip')) scheduleHide();
  });
  tip && tip.addEventListener('mouseover', () => clearTimeout(hideTimer));
  tip && tip.addEventListener('mouseout', scheduleHide);
  window.addEventListener('scroll', () => { tip.hidden = true; }, true);

  window.ChainTrace = { buildTrace, entryKey, expectedTraceKeys: () => Object.keys(traces) };
})();
