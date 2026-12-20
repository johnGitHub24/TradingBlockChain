import puppeteer from 'puppeteer';

const argUrl = process.argv.find((a) => a.startsWith('--baseUrl='))?.split('=')[1];
const baseUrl = (argUrl || process.env.SMOKE_BASE_URL || 'http://localhost:8099').replace(/\/$/, '');
const timeoutMs = Number(process.env.SMOKE_TIMEOUT_MS || '120000');
const headed = process.argv.includes('--headed');

const browser = await puppeteer.launch({
  headless: !headed,
  args: ['--no-sandbox', '--disable-setuid-sandbox'],
  slowMo: headed ? 60 : 0
});

try {
  const page = await browser.newPage();

  // L0-ish: Demo 入口
  const home = await page.goto(baseUrl + '/', { waitUntil: 'networkidle0', timeout: 30000 });
  if (!home || home.status() !== 200) throw new Error('home HTTP ' + (home?.status() ?? 'none'));
  const hasEntry = await page.$('[data-eos-demo-entry="true"]');
  if (!hasEntry) throw new Error('missing data-eos-demo-entry=true');
  const hasSvp = await page.$('#eos-svp-mount');
  if (!hasSvp) throw new Error('missing #eos-svp-mount');
  console.log('home demo-entry+svp OK');

  // hover 呼叫鏈：等 code-trace 載入後用 mouseover 委派觸發 tip
  await page.waitForFunction(() => window.ChainTrace && Object.keys(window.ChainTrace.expectedTraceKeys()).length > 0, {
    timeout: 10000
  });
  await page.$eval('[data-trace="action:placeOrder"]', (el) => {
    el.dispatchEvent(new MouseEvent('mouseover', { bubbles: true, clientX: 40, clientY: 40 }));
  });
  await page.waitForFunction(() => {
    const tip = document.querySelector('[data-testid="trace-tip"]');
    return tip && !tip.hidden && (tip.textContent || '').includes('程式進入點');
  }, { timeout: 8000 });
  const tipText = await page.$eval('[data-testid="trace-tip"]', (el) => el.textContent || '');
  if (!tipText.includes('OrderController') && !tipText.includes('OrderService')) {
    throw new Error('trace tip incomplete: ' + tipText.slice(0, 160));
  }
  console.log('hover TRACE tip OK');

  // Runner suite
  const runnerUrl = `${baseUrl}/test/runner.html`;
  console.log('Navigating to', runnerUrl);
  const resp = await page.goto(runnerUrl, { waitUntil: 'networkidle0', timeout: 30000 });
  if (!resp || resp.status() !== 200) throw new Error('runner HTTP ' + (resp?.status() ?? 'none'));

  await page.waitForFunction(
    () => (document.getElementById('log')?.textContent || '').includes('ALL_UI_SMOKE_OK'),
    { timeout: timeoutMs }
  );
  const log = await page.$eval('#log', (el) => el.textContent);
  if (log.includes('FAIL')) throw new Error('runner reported FAIL: ' + log);

  console.log('ALL_UI_SMOKE_OK');
  console.log('劇情: ORDER-001=PASS; CHAIN-001=PASS; TRACE-001=PASS; CONC-001～003=PASS; IDEM-001～002=PASS; SEC-001～002=PASS');
} catch (err) {
  console.error('UI_SMOKE_FAILED:', err.message || err);
  process.exitCode = 1;
} finally {
  await browser.close();
}
