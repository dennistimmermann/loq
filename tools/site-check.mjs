// node tools/site-check.mjs [out-dir]: serves docs/ under /loq/ (its GitHub Pages path) on localhost and checks
// every page at 1440 and 390 px wide, dark and light, in headless Chrome. Full-page screenshots go to out-dir
// (default: $TMPDIR/loq-site). Exits 1 on any failure.
// Needs the global @playwright/cli (its playwright-core) and Chrome.
import { createServer } from 'node:http';
import { execSync } from 'node:child_process';
import { createRequire } from 'node:module';
import { mkdirSync, readFileSync, readdirSync, existsSync, statSync } from 'node:fs';
import { extname, join, normalize } from 'node:path';
import { tmpdir } from 'node:os';

const root = new URL('..', import.meta.url).pathname;
const docs = join(root, 'docs');
const out = process.argv[2] ?? join(tmpdir(), 'loq-site');
const PREFIX = '/loq/';
const WIDTHS = [1440, 390];
const SCHEMES = ['dark', 'light'];
const HEIGHT = 900;
mkdirSync(out, { recursive: true });

const require = createRequire(import.meta.url);
const { chromium } = require(execSync('npm root -g').toString().trim() + '/@playwright/cli/node_modules/playwright-core');

// ---------------------------------------------------------------- server
const TYPES = { '.html': 'text/html; charset=utf-8', '.css': 'text/css', '.js': 'text/javascript', '.svg': 'image/svg+xml',
  '.jpg': 'image/jpeg', '.woff2': 'font/woff2', '.txt': 'text/plain; charset=utf-8' };

const server = createServer((req, res) => {
  const path = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  let file = path.startsWith(PREFIX) ? normalize(join(docs, path.slice(PREFIX.length))) : null;
  if (file && existsSync(file) && statSync(file).isDirectory()) file = join(file, 'index.html');
  const found = file?.startsWith(docs) && existsSync(file);
  const body = found ? readFileSync(file) : readFileSync(join(docs, '404.html'));
  res.writeHead(found ? 200 : 404, { 'content-type': TYPES[found ? extname(file) : '.html'] ?? 'application/octet-stream' });
  res.end(body);
});
await new Promise(r => server.listen(0, '127.0.0.1', r));
const base = `http://127.0.0.1:${server.address().port}${PREFIX}`;

// ---------------------------------------------------------------- pages
const failures = [];
const fail = (page, what) => failures.push(`${page}: ${what}`);
const external = new Set();
const pages = readdirSync(docs).filter(f => f.endsWith('.html')).sort();
const browser = await chromium.launch({ channel: 'chrome' });
const status = new Map();

for (const name of pages) for (const colorScheme of SCHEMES) for (const width of WIDTHS) {
  const page = await browser.newPage({ viewport: { width, height: HEIGHT }, colorScheme });
  const tag = `${name} @${width} ${colorScheme}`;

  await page.route('**/*', route => {
    const url = new URL(route.request().url());
    if (url.hostname === '127.0.0.1') return route.continue();
    fail(tag, `request to ${url.origin}`);
    return route.abort();
  });
  page.on('console', m => m.type() === 'error' && fail(tag, `console error: ${m.text()}`));
  page.on('pageerror', e => fail(tag, `page error: ${e.message}`));
  page.on('response', r => r.status() >= 400 && new URL(r.url()).pathname !== PREFIX + name && fail(tag, `${r.status()} ${r.url()}`));

  await page.goto(base + name, { waitUntil: 'networkidle' });
  await page.evaluate(() => document.fonts.ready);
  await page.screenshot({ path: join(out, `${name.replace('.html', '')}-${width}-${colorScheme}.png`), fullPage: true });

  const facts = await page.evaluate(() => ({
    scroll: document.documentElement.scrollWidth - innerWidth,
    lang: document.documentElement.lang,
    h1: document.querySelectorAll('h1').length,
    levels: [...document.querySelectorAll('h1,h2,h3,h4,h5,h6')].map(h => +h.tagName[1]),
    noAlt: [...document.images].filter(i => !i.hasAttribute('alt')).map(i => i.src),
    headings: [...document.querySelectorAll('h2,h3')].map(h => h.textContent.trim()),
    text: document.body.innerText,
    links: [...document.querySelectorAll('[href],[src]')].map(e => e.href || e.src).filter(Boolean),
    fonts: [...document.fonts].filter(f => f.status !== 'loaded').map(f => f.family),
    download: document.querySelector('.top .button')?.getBoundingClientRect().bottom,
  }));
  await page.close();

  if (width === 390 && facts.scroll > 0) fail(tag, `scrolls sideways by ${facts.scroll}px`);
  if (name === 'index.html' && !(facts.download <= HEIGHT)) fail(tag, 'no download button on the first screen');
  if (width !== WIDTHS[0] || colorScheme !== SCHEMES[0]) continue;   // the rest depends on neither

  if (!facts.lang) fail(name, 'no lang');
  if (facts.h1 !== 1) fail(name, `${facts.h1} h1`);
  facts.levels.forEach((l, i) => i && l > facts.levels[i - 1] + 1 && fail(name, `heading skips from h${facts.levels[i - 1]} to h${l}`));
  facts.noAlt.forEach(src => fail(name, `img without alt: ${src}`));
  // Every face the stylesheet declares is one the page uses, so each must have loaded from this site.
  if (name === 'index.html') facts.fonts.forEach(f => fail(name, `font not loaded: ${f}`));

  // Copy lint: only the tells that are never literal. Everything else is for reading.
  if (facts.text.includes('—')) fail(name, 'em dash in the copy');
  for (const h of facts.headings) {
    const words = h.split(/\s+/).slice(1).filter(w => /^[\p{L}’']{4,}/u.test(w));
    if (words.length >= 2 && words.every(w => /^\p{Lu}/u.test(w))) fail(name, `Title Case heading: "${h}"`);
  }

  for (const link of facts.links) {
    const url = new URL(link);
    if (!url.protocol.startsWith('http')) continue;
    if (url.host !== new URL(base).host) { external.add(url.origin + url.pathname); continue; }
    url.hash = '';
    if (!status.has(url.href)) status.set(url.href, (await fetch(url)).status);
    if (status.get(url.href) !== 200) fail(name, `${status.get(url.href)} ${url.pathname}`);
  }
}

// ---------------------------------------------------------------- the record's switch
// CSS only (:has() on two radios), checked under reduced motion, where every change is instant.
{
  const page = await browser.newPage({ viewport: { width: 1440, height: HEIGHT }, reducedMotion: 'reduce' });
  await page.goto(base + 'index.html', { waitUntil: 'networkidle' });

  // With Loq the marker lies on every listed name and its answer reads "struck out"; without, on none.
  const look = () => page.evaluate(() => ({
    rows: document.querySelectorAll('.sheet li').length,
    listed: document.querySelectorAll('.sheet .hit').length,
    marked: [...document.querySelectorAll('.sheet mark')].filter(m => new DOMMatrix(getComputedStyle(m, '::before').transform).a > 0).length,
    struck: [...document.querySelectorAll('.sheet .a')].filter(a => a.innerText.trim() === 'struck out').length,
    sum: document.querySelector('.sum').innerText.trim(),
  }));
  const expect = async (what, on) => {
    const got = await look();
    const want = on ? got.listed : 0;
    const sum = `${got.rows} lookups, ${on ? got.listed + ' struck out' : 'all passed on'}.`;
    if (!got.listed || got.marked !== want || got.struck !== want || got.sum !== sum) fail('index.html', `${what}: ${JSON.stringify(got)}`);
  };
  const radio = name => page.getByRole('radio', { name, exact: true });

  await expect('on load', true);
  await page.getByText('Without', { exact: true }).click();
  await expect('Without, by mouse', false);
  await page.getByText('With Loq', { exact: true }).click();
  await expect('With Loq, by mouse', true);

  await radio('With Loq').focus();
  await page.keyboard.press('ArrowRight');
  await expect('Without, by keyboard', false);
  if (!await radio('Without').evaluate(e => e === document.activeElement)) fail('index.html', 'the arrow key does not move the focus');
  await page.keyboard.press('ArrowLeft');
  await expect('With Loq, by keyboard', true);
  await page.close();
}

await browser.close();
server.close();

console.log(`${pages.length} pages, screenshots in ${out}`);
console.log(`external links, not fetched:\n  ${[...external].sort().join('\n  ')}`);
if (failures.length) {
  console.log(`\n${failures.length} failure(s):\n  ${[...new Set(failures)].join('\n  ')}`);
  process.exit(1);
}
console.log('site ok');
