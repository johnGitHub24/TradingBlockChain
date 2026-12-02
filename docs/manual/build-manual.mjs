/**
 * 【職責】TradingBlockChain 操作手冊執行器（EOS 機制 5）：依 flows.mjs 截圖＋紅框。
 */
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { meta, chapters, steps } from './flows.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const projectRoot = path.resolve(__dirname, '../..');
const requireFromSmoke = createRequire(path.resolve(__dirname, '../ui-smoke/package.json'));
const pptrModule = requireFromSmoke('puppeteer');
const puppeteer = pptrModule.default ?? pptrModule;

const arg = (name) => process.argv.find((a) => a.startsWith(`--${name}=`))?.split('=').slice(1).join('=');
const baseUrl = (arg('baseUrl') || process.env.MANUAL_BASE_URL || 'http://localhost:8099').replace(/\/$/, '');
const headed = process.argv.includes('--headed');
const outDir = __dirname;
const shotsDir = path.join(outDir, 'shots');
const htmlFile = path.join(outDir, '操作手冊.html');
const mdFile = path.join(outDir, '操作手冊.md');

let codeTrace = null;
const ctPath = path.join(projectRoot, 'src/main/resources/static/code-trace.json');
if (fs.existsSync(ctPath)) {
  try { codeTrace = JSON.parse(fs.readFileSync(ctPath, 'utf8')); } catch { codeTrace = null; }
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const resolve = (v, s) => (typeof v === 'function' ? v(s) : v);

function createUi(page) {
  return {
    page,
    async open(pathSuffix = '/') {
      const url = `${baseUrl}${pathSuffix.startsWith('/') ? pathSuffix : '/' + pathSuffix}`;
      await page.goto(url, { waitUntil: 'networkidle2', timeout: 45000 });
      await page.addStyleTag({ content: 'html{scroll-behavior:auto !important}' });
      await page.waitForSelector('[data-eos-demo-entry="true"]', { visible: true, timeout: 20000 });
      await page.waitForSelector('[data-testid="btn-create"]', { visible: true, timeout: 15000 });
      await page.waitForNetworkIdle({ idleTime: 300, timeout: 8000 }).catch(() => {});
      await sleep(200);
    },
    async createAccount() {
      const user = 'manual_' + Date.now().toString().slice(-8);
      await page.evaluate((u) => {
        document.getElementById('username').value = u;
        document.getElementById('password').value = 'secret12';
      }, user);
      const [resp] = await Promise.all([
        page.waitForResponse((r) => r.url().includes('/api/accounts') && r.request().method() === 'POST', { timeout: 20000 }),
        page.click('[data-testid="btn-create"]')
      ]);
      const body = await resp.json().catch(() => ({}));
      if (resp.status() !== 201) throw new Error(`create HTTP ${resp.status()} ${JSON.stringify(body)}`);
      await page.waitForFunction(() => (document.getElementById('account-out')?.textContent || '').includes('accountId'), { timeout: 10000 });
      await sleep(300);
      return body;
    },
    async deposit(asset, amount) {
      await page.select('#asset', asset);
      await page.evaluate((a) => { document.getElementById('amount').value = a; }, amount);
      const [resp] = await Promise.all([
        page.waitForResponse((r) => r.url().includes('/wallets/deposit') && r.request().method() === 'POST', { timeout: 20000 }),
        page.click('[data-testid="btn-deposit"]')
      ]);
      const body = await resp.json().catch(() => ({}));
      if (!resp.ok()) throw new Error(`deposit HTTP ${resp.status()} ${JSON.stringify(body)}`);
      await sleep(300);
      return body;
    },
    async placeOrder(side, price, qty) {
      await page.select('#side', side);
      await page.evaluate((p, q) => {
        document.getElementById('price').value = p;
        document.getElementById('qty').value = q;
      }, price, qty);
      const [resp] = await Promise.all([
        page.waitForResponse((r) => r.url().endsWith('/api/orders') && r.request().method() === 'POST', { timeout: 20000 }),
        page.click('[data-testid="btn-order"]')
      ]);
      const body = await resp.json().catch(() => ({}));
      if (resp.status() !== 201) throw new Error(`order HTTP ${resp.status()} ${JSON.stringify(body)}`);
      await sleep(300);
      return body;
    },
    async verifyChain() {
      const [resp] = await Promise.all([
        page.waitForResponse((r) => r.url().includes('/blockchain/verify') && r.request().method() === 'GET', { timeout: 15000 }),
        page.click('[data-testid="btn-verify"]')
      ]);
      const body = await resp.json().catch(() => ({}));
      if (!resp.ok()) throw new Error(`verify HTTP ${resp.status()}`);
      if (!body.valid) throw new Error('chain invalid: ' + body.message);
      await sleep(300);
      return body;
    },
    async chainDeposit(amount) {
      await page.$eval('[data-testid="chain-bridge-panel"]', (el) => el.scrollIntoView({ block: 'center' }));
      await page.evaluate((a) => {
        const acc = document.getElementById('accountId')?.value;
        if (acc) {
          document.getElementById('chainAccountId').value = acc;
          document.getElementById('fromAccountId').value = acc;
        }
        document.getElementById('chainDepositAmount').value = a;
      }, amount);
      const [resp] = await Promise.all([
        page.waitForResponse((r) => r.url().includes('/api/chain/deposit') && r.request().method() === 'POST', { timeout: 20000 }),
        page.click('[data-testid="btn-chain-deposit"]')
      ]);
      const body = await resp.json().catch(() => ({}));
      if (!resp.ok()) throw new Error(`chainDeposit HTTP ${resp.status()} ${JSON.stringify(body)}`);
      await page.waitForFunction(() => (document.getElementById('chain-out')?.textContent || '').includes('CONFIRMED'), { timeout: 10000 });
      await sleep(300);
      return body;
    },
    async ensureCounterparty() {
      const user = 'cp_' + Date.now().toString().slice(-8);
      const body = await page.evaluate(async (u) => {
        const res = await fetch('/api/accounts', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ username: u, password: 'secret12' })
        });
        const json = await res.json();
        if (!res.ok) throw new Error('counterparty ' + res.status);
        document.getElementById('toAccountId').value = json.accountId;
        return json;
      }, user);
      await sleep(200);
      return body;
    },
    async chainTransfer(amount) {
      await page.$eval('[data-testid="chain-bridge-panel"]', (el) => el.scrollIntoView({ block: 'center' }));
      await page.evaluate((a) => {
        document.getElementById('transferAmount').value = a;
        const acc = document.getElementById('accountId')?.value;
        if (acc) document.getElementById('fromAccountId').value = acc;
      }, amount);
      const [resp] = await Promise.all([
        page.waitForResponse((r) => r.url().endsWith('/api/transfers') && r.request().method() === 'POST', { timeout: 20000 }),
        page.click('[data-testid="btn-chain-transfer"]')
      ]);
      const body = await resp.json().catch(() => ({}));
      if (!resp.ok()) throw new Error(`chainTransfer HTTP ${resp.status()} ${JSON.stringify(body)}`);
      await page.waitForFunction(() => (document.getElementById('chain-out')?.textContent || '').includes('CONFIRMED'), { timeout: 10000 });
      await sleep(300);
      return body;
    },
    async showTrace(key) {
      await page.waitForFunction(() => window.ChainTrace && Object.keys(window.ChainTrace.expectedTraceKeys()).length > 0, { timeout: 10000 });
      await page.$eval(`[data-trace="${key}"]`, (el) => {
        el.scrollIntoView({ block: 'center' });
        el.dispatchEvent(new MouseEvent('mouseover', { bubbles: true, clientX: 120, clientY: 200 }));
      });
      await page.waitForFunction(() => {
        const tip = document.querySelector('[data-testid="trace-tip"]');
        return tip && !tip.hidden && (tip.textContent || '').includes('程式進入點');
      }, { timeout: 8000 });
      // 截圖用固定可見複本（避免 tip 被 mouseout／hidden 搶掉）
      await page.evaluate(() => {
        const tip = document.querySelector('[data-testid="trace-tip"]');
        document.getElementById('trace-tip-shot')?.remove();
        const clone = document.createElement('div');
        clone.id = 'trace-tip-shot';
        clone.setAttribute('data-testid', 'trace-tip-shot');
        clone.innerHTML = tip ? tip.innerHTML : 'trace tip';
        clone.style.cssText = 'position:fixed;left:24px;top:100px;z-index:5001;max-width:420px;'
          + 'background:#111827;border:1px solid #3d9cfd;border-radius:8px;padding:0.75rem;'
          + 'font-size:0.8rem;color:#e7ecf3;box-shadow:0 8px 24px rgba(0,0,0,.45)';
        document.body.appendChild(clone);
      });
      await page.waitForSelector('[data-testid="trace-tip-shot"]', { visible: true, timeout: 5000 });
      await sleep(200);
    }
  };
}

function drawCallouts(items, viewportOnly) {
  document.getElementById('__manual_anno')?.remove();
  const layer = document.createElement('div');
  layer.id = '__manual_anno';
  layer.style.cssText = 'position:absolute;left:0;top:0;width:0;height:0;z-index:2147483647;pointer-events:none';
  document.body.appendChild(layer);
  const missing = [];
  const outside = [];
  items.forEach((it, i) => {
    const sel = typeof it === 'string' ? it : it.sel;
    const optional = typeof it === 'object' && it.optional;
    const el = document.querySelector(sel);
    const r = el?.getBoundingClientRect();
    if (!r || r.width === 0 || r.height === 0) {
      if (!optional) missing.push(sel);
      return;
    }
    if (viewportOnly && (r.top < 0 || r.bottom > window.innerHeight)) outside.push(sel);
    const x = r.left + window.scrollX;
    const y = r.top + window.scrollY;
    const box = document.createElement('div');
    box.style.cssText = `position:absolute;left:${x - 4}px;top:${y - 4}px;width:${r.width + 8}px;height:${r.height + 8}px;`
      + 'border:3px solid #ff3b30;border-radius:8px;box-shadow:0 0 0 2px rgba(255,255,255,.65),0 0 14px rgba(255,59,48,.55)';
    const badge = document.createElement('div');
    badge.textContent = String(i + 1);
    badge.style.cssText = `position:absolute;left:${Math.max(2, x - 16)}px;top:${Math.max(2, y - 16)}px;width:28px;height:28px;`
      + 'border-radius:50%;background:#ff3b30;color:#fff;font:700 15px/28px system-ui,sans-serif;text-align:center;'
      + 'box-shadow:0 1px 4px rgba(0,0,0,.5);border:2px solid #fff';
    layer.append(box, badge);
  });
  return { missing, outside };
}

async function capture(page, step, file) {
  if (!step.keepScroll) await page.mouse.move(2, 2);
  if (step.scrollTo) {
    await page.$eval(step.scrollTo, (e) => { e.scrollIntoView({ block: 'start' }); window.scrollBy(0, -70); }).catch(() => {});
  } else if (!step.keepScroll) {
    await page.evaluate(() => window.scrollTo(0, 0));
  }
  await sleep(150);
  const payload = step.callouts.map((c) => ({ sel: c.sel, optional: !!c.optional }));
  const { missing, outside } = await page.evaluate(drawCallouts, payload, step.shot === 'viewport');
  if (missing.length) throw new Error(`標註元素找不到：${missing.join(' | ')}`);
  if (outside.length) throw new Error(`標註元素在截圖範圍外：${outside.join(' | ')}`);
  await page.screenshot({ path: file, fullPage: step.shot !== 'viewport' });
  await page.evaluate(() => document.getElementById('__manual_anno')?.remove());
}

function traceInfo(key) {
  if (!codeTrace?.traces?.[key]) return null;
  const t = codeTrace.traces[key];
  const hops = t.chain || [];
  const methods = codeTrace.methods || {};
  const entries = codeTrace.entries || {};
  const e = t.entry || {};
  const entryKey = e.kind === 'HTTP' ? `${e.method} ${e.path}` : null;
  return {
    zh: t.zh || key,
    entry: entryKey || key,
    entryZh: entryKey ? (entries[entryKey] || '') : '',
    hops: hops.map((ref) => {
      const s = String(ref);
      const short = s.includes('#') ? s.slice(s.lastIndexOf('.') + 1).replace('#', '.') : s;
      return { short, zh: methods[s] || '' };
    })
  };
}

const esc = (s) => String(s ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const inline = (s) => esc(s).replace(/`([^`]+)`/g, '<code>$1</code>');
function stepNo(st) {
  const ci = chapters.findIndex((c) => c.id === st.chapter);
  const si = steps.filter((x) => x.chapter === st.chapter).indexOf(st);
  return `${ci + 1}.${si + 1}`;
}

function overviewHtml(results) {
  const rows = chapters.map((c, ci) => {
    const nodes = steps.filter((x) => x.chapter === c.id).map((x) => {
      const r = results[x.id];
      return `<a class="ov-node" href="#step-${x.id}"><img src="shots/${r.file}" alt=""><span><b>${stepNo(x)}</b> ${esc(x.title)}</span></a>`;
    }).join('<span class="ov-arrow">→</span>');
    return `<div class="ov-chapter"><div class="ov-ch-title">${ci + 1}. ${esc(c.title)}</div><div class="ov-steps">${nodes}</div></div>`;
  }).join('<div class="ov-down">↓</div>');
  return `<section id="overview"><h2>導覽圖</h2><p class="muted">點縮圖跳步驟。</p>${rows}</section>`;
}

function stepHtml(st, r, s) {
  const callouts = st.callouts.map((c, i) => `<li><span class="num">${i + 1}</span>${inline(resolve(c.text, s))}</li>`).join('');
  const ops = resolve(st.ops, s).map((o) => `<li>${inline(o)}</li>`).join('');
  const cases = (st.cases || []).map((c) => `<span class="case">${esc(c)}</span>`).join(' ') || '<span class="muted">—</span>';
  const t = st.traceKey ? traceInfo(st.traceKey) : null;
  const traceBlock = t
    ? `<details class="trace"><summary>背後程式 <code>${esc(st.traceKey)}</code></summary>
      <p>${esc(t.zh)}</p>
      ${t.entryZh ? `<p class="muted">${esc(t.entry)} — ${esc(t.entryZh)}</p>` : ''}
      <ol>${t.hops.map((h) => `<li><code>${esc(h.short)}</code>${h.zh ? ` <span class="muted">${esc(h.zh)}</span>` : ''}</li>`).join('')}</ol>
    </details>`
    : '';
  return `<article class="step" id="step-${st.id}">
  <h3><span class="no">${stepNo(st)}</span>${esc(st.title)}</h3>
  <p class="purpose">${inline(resolve(st.purpose, s))}</p>
  <a class="shot" href="shots/${r.file}" target="_blank"><img src="shots/${r.file}" alt="${esc(st.title)}" loading="lazy"></a>
  <div class="cols"><div><h4>畫面標註</h4><ol class="callouts">${callouts}</ol></div>
  <div><h4>操作步驟</h4><ol>${ops}</ol><h4>預期結果</h4><p>${inline(resolve(st.expect, s))}</p>
  <h4>API／案例</h4><p><code>${esc(st.api || '—')}</code></p><p>${cases}</p></div></div>${traceBlock}</article>`;
}

function renderHtml(results, s, info) {
  const toc = chapters.map((c, ci) => `<li><a href="#ch-${c.id}">${ci + 1}. ${esc(c.title)}</a><ol>${steps.filter((x) => x.chapter === c.id).map((x) => `<li><a href="#step-${x.id}">${stepNo(x)} ${esc(x.title)}</a></li>`).join('')}</ol></li>`).join('');
  const body = chapters.map((c, ci) => `<section class="chapter" id="ch-${c.id}"><h2>${ci + 1}. ${esc(c.title)}</h2>${steps.filter((x) => x.chapter === c.id).map((x) => stepHtml(x, results[x.id], s)).join('\n')}</section>`).join('\n');
  const prereq = (meta.prereq || []).map((p) => `<tr><td>${esc(p.item)}</td><td><code>${esc(p.value)}</code></td><td>${inline(p.note)}</td></tr>`).join('');
  return `<!doctype html><html lang="zh-Hant"><head><meta charset="utf-8"><title>${esc(meta.title)}</title>
<style>
:root{--bg:#0f1720;--card:#16212d;--line:#26384a;--fg:#e6edf3;--muted:#8b9cb3;--acc:#4da3ff;--red:#ff3b30}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--fg);font:15px/1.7 "Microsoft JhengHei",system-ui,sans-serif}
.wrap{max-width:1180px;margin:0 auto;padding:24px}a{color:var(--acc)}code{background:#0b1218;border:1px solid var(--line);border-radius:4px;padding:0 5px}
.muted{color:var(--muted)}nav.toc{background:var(--card);border:1px solid var(--line);border-radius:10px;padding:8px 20px}
table.acc{border-collapse:collapse;width:100%;margin:8px 0 20px}table.acc td,table.acc th{border:1px solid var(--line);padding:6px 10px;text-align:left}
#overview{background:var(--card);border:1px solid var(--line);border-radius:12px;padding:16px 20px;margin:20px 0}
.ov-chapter{border:1px dashed var(--line);border-radius:10px;padding:10px}.ov-ch-title{font-weight:700;margin-bottom:8px}
.ov-steps{display:flex;flex-wrap:wrap;align-items:center;gap:6px}.ov-arrow,.ov-down{color:var(--acc);font-weight:700}
.ov-node{display:flex;flex-direction:column;width:170px;background:#0b1218;border:1px solid var(--line);border-radius:8px;overflow:hidden;text-decoration:none;color:var(--fg);font-size:13px}
.ov-node img{width:100%;height:96px;object-fit:cover;object-position:top}.ov-node span{padding:4px 8px}
.chapter>h2{border-left:5px solid var(--acc);padding-left:10px;margin-top:40px}
.step{background:var(--card);border:1px solid var(--line);border-radius:12px;padding:16px 20px;margin:18px 0}
.step .no{background:var(--acc);color:#04111f;border-radius:6px;padding:0 8px;margin-right:8px}
.shot img{width:100%;border:1px solid var(--line);border-radius:8px;display:block}
.cols{display:grid;grid-template-columns:1fr 1fr;gap:20px}@media(max-width:860px){.cols{grid-template-columns:1fr}}
ol.callouts{list-style:none;padding:0}ol.callouts li{margin:6px 0;display:flex;gap:8px}
.num{flex:none;width:24px;height:24px;border-radius:50%;background:var(--red);color:#fff;font-weight:700;text-align:center;line-height:24px}
.case{display:inline-block;background:#0b1218;border:1px solid var(--line);border-radius:999px;padding:0 10px;font-size:12px}
footer{color:var(--muted);border-top:1px solid var(--line);margin-top:40px;padding-top:12px}
</style></head><body><div class="wrap">
<header><h1>${esc(meta.title)}</h1><p class="muted">${esc(meta.subtitle || '')}</p>
<p class="muted">${esc(info.when)} · <code>${esc(baseUrl)}</code> · <code>docs/run-manual.ps1</code></p></header>
<h2>前置條件</h2><table class="acc"><tr><th>項目</th><th>值</th><th>說明</th></tr>${prereq}</table>
${overviewHtml(results)}
<nav class="toc"><h2>目錄</h2><ol>${toc}</ol></nav>
${body}
<footer><p>重產：服務 UP 後執行 <code>.\\docs\\run-manual.ps1</code>。劇本 <code>docs/manual/flows.mjs</code>。</p></footer>
</div></body></html>`;
}

function renderMd(results, s, info) {
  const L = [`# ${meta.title}`, '', `> ${meta.subtitle || ''}`, '', `${info.when} · \`${baseUrl}\``, ''];
  L.push('## 導覽圖', '', '![導覽圖](shots/00-overview.png)', '');
  chapters.forEach((c, ci) => {
    L.push(`## ${ci + 1}. ${c.title}`);
    steps.filter((x) => x.chapter === c.id).forEach((st) => {
      L.push('', `### ${stepNo(st)} ${st.title}`, '', resolve(st.purpose, s), '', `![${st.title}](shots/${results[st.id].file})`, '');
    });
  });
  return L.join('\n');
}

const browser = await puppeteer.launch({
  headless: !headed,
  args: ['--no-sandbox', '--disable-setuid-sandbox'],
  defaultViewport: { width: 1440, height: 900 },
  slowMo: headed ? 40 : 0
});
const state = {};
const results = {};
let current = null;
try {
  fs.mkdirSync(shotsDir, { recursive: true });
  for (const f of fs.readdirSync(shotsDir)) if (f.endsWith('.png')) fs.unlinkSync(path.join(shotsDir, f));
  const page = await (await browser.createBrowserContext()).newPage();
  const ui = createUi(page);
  let n = 1;
  for (const st of steps) {
    current = { st, page };
    const file = `${String(n).padStart(2, '0')}-${st.id}.png`;
    await st.run({ ui, state, page });
    await capture(page, st, path.join(shotsDir, file));
    results[st.id] = { file };
    console.log(`  ok  ${stepNo(st)} ${st.title} → shots/${file}`);
    n += 1;
  }
  current = null;
  const info = { when: new Date().toLocaleString('zh-TW', { hour12: false }) };
  fs.writeFileSync(htmlFile, renderHtml(results, state, info), 'utf8');
  const ov = await page.browserContext().newPage();
  await ov.goto(pathToFileURL(htmlFile).href, { waitUntil: 'load' });
  await (await ov.$('#overview')).screenshot({ path: path.join(shotsDir, '00-overview.png') });
  fs.writeFileSync(mdFile, renderMd(results, state, info), 'utf8');
  console.log(`MANUAL_OK ${steps.length} steps → ${path.relative(projectRoot, htmlFile)}`);
} catch (err) {
  console.error('MANUAL_FAILED:', current ? `${current.st.id}: ` : '', err.message || err);
  if (current) await current.page.screenshot({ path: path.join(shotsDir, `_fail-${current.st.id}.png`), fullPage: true }).catch(() => {});
  process.exitCode = 1;
} finally {
  await browser.close();
}
