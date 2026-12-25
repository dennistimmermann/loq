// node tools/site-check.mjs [out-dir]: serves docs/ under /loq/ (its GitHub Pages path) on localhost and checks
// every page at 1440, 390, 320 and 2560 px wide, dark and light, in headless Chrome. Full-page screenshots go to out-dir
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
const WIDTHS = [1440, 390, 320, 2560];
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
    // The content's width over --max, which is in rem.
    wide: document.querySelector('main').getBoundingClientRect().width / parseFloat(getComputedStyle(document.documentElement).fontSize) - parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--max')),
    lang: document.documentElement.lang,
    h1: document.querySelectorAll('h1').length,
    levels: [...document.querySelectorAll('h1,h2,h3,h4,h5,h6')].map(h => +h.tagName[1]),
    noAlt: [...document.images].filter(i => !i.hasAttribute('alt')).map(i => i.src),
    headings: [...document.querySelectorAll('h2,h3')].map(h => h.textContent.trim()),
    text: document.body.innerText,
    links: [...document.querySelectorAll(':is(a,link)[href],[src]')].map(e => e.href || e.src).filter(Boolean),
    fonts: [...document.fonts].filter(f => f.status !== 'loaded').map(f => f.family),
    download: document.querySelector('.top .button')?.getBoundingClientRect().bottom,
    // The drawn app: how many, whether it reads as one labelled picture, and by how much its content spills out of its screen.
    mock: [...document.querySelectorAll('.phone')].map(p => {
      const screen = p.firstElementChild, app = screen.firstElementChild;
      return { top: p.getBoundingClientRect().top,
        picture: p.getAttribute('role') === 'img' && !!p.getAttribute('aria-label') && screen.getAttribute('aria-hidden') === 'true',
        spill: Math.max(app.scrollHeight - screen.clientHeight, app.scrollWidth - screen.clientWidth),
        cut: [...app.querySelectorAll('b,p,small,span')].filter(e => e.scrollWidth > e.clientWidth).map(e => e.textContent) };
    }),
    middle: [...document.querySelectorAll('main > *')].findIndex(e => e.matches('.shot')),
    parts: document.querySelectorAll('main > *').length,
  }));
  await page.close();

  if (facts.scroll > 0) fail(tag, `scrolls sideways by ${facts.scroll}px`);
  if (!(facts.wide <= 0)) fail(tag, `the content is ${facts.wide}rem wider than --max`);
  if (name === 'index.html' && !(facts.download <= HEIGHT)) fail(tag, 'no download button on the first screen');
  // The drawn app: one, in the middle of the page and below the first screen, a labelled picture with nothing cut off.
  if (name === 'index.html') {
    const [mock, ...more] = facts.mock;
    if (!mock || more.length) fail(tag, `${facts.mock.length} drawings of the app`);
    else {
      if (!(mock.top > HEIGHT && facts.middle > 0 && facts.middle < facts.parts - 1)) fail(tag, `the app's drawing is not in the middle: ${mock.top}px down, part ${facts.middle + 1} of ${facts.parts}`);
      if (!mock.picture) fail(tag, "the app's drawing is not a labelled picture (role img, aria-label, content aria-hidden)");
      if (mock.spill > 0) fail(tag, `the app's drawing spills out of its screen by ${mock.spill}px`);
      mock.cut.forEach(t => fail(tag, `cut off in the app's drawing: "${t}"`));
    }
  }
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

await browser.close();
server.close();

console.log(`${pages.length} pages, screenshots in ${out}`);
console.log(`external links, not fetched:\n  ${[...external].sort().join('\n  ')}`);
if (failures.length) {
  console.log(`\n${failures.length} failure(s):\n  ${[...new Set(failures)].join('\n  ')}`);
  process.exit(1);
}
console.log('site ok');
