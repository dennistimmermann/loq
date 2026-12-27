// node tools/make-og.mjs: renders tools/og.html (the lockup, headline and names of docs/index.html on a 1200 x 630 card,
// on black) in headless Chrome and writes docs/share/og.jpg.
// Needs the global @playwright/cli (its playwright-core) and Chrome.
import { createServer } from 'node:http';
import { execSync } from 'node:child_process';
import { createRequire } from 'node:module';
import { existsSync, mkdirSync, readFileSync, statSync } from 'node:fs';
import { extname, join, normalize } from 'node:path';

const root = new URL('..', import.meta.url).pathname;
const share = join(root, 'docs/share');
mkdirSync(share, { recursive: true });

const require = createRequire(import.meta.url);
const { chromium } = require(execSync('npm root -g').toString().trim() + '/@playwright/cli/node_modules/playwright-core');

const index = readFileSync(join(root, 'docs/index.html'), 'utf8');
const cut = (from, to) => index.slice(index.indexOf(from), index.indexOf(to, index.indexOf(from)) + to.length);
// The rolling names stand still on the card: its first three lines, as without JavaScript.
const card = cut('<a class="lockup"', '</a>') + cut('<h1>', '</h1>') + cut('<p class="run">', '</p>') + cut('<p class="run feed">', '</p>');
const TYPES = { '.html': 'text/html; charset=utf-8', '.css': 'text/css', '.woff2': 'font/woff2' };
const server = createServer((req, res) => {
  const file = normalize(join(root, decodeURIComponent(new URL(req.url, 'http://x').pathname)));
  if (!file.startsWith(root) || !existsSync(file)) return res.writeHead(404).end();
  let body = readFileSync(file);
  if (file.endsWith('og.html')) body = body.toString().replace('<body>', () => '<body>' + card);
  res.writeHead(200, { 'content-type': TYPES[extname(file)] ?? 'application/octet-stream' }).end(body);
});
await new Promise(r => server.listen(0, '127.0.0.1', r));

const browser = await chromium.launch({ channel: 'chrome' });
const page = await browser.newPage({ viewport: { width: 1200, height: 630 }, colorScheme: 'dark' });
await page.goto(`http://127.0.0.1:${server.address().port}/tools/og.html`, { waitUntil: 'networkidle' });
await page.evaluate(() => document.fonts.ready);
// The card must hold the whole paragraph.
const bottom = await page.evaluate(() => document.querySelector('.feed').getBoundingClientRect().bottom);
await page.screenshot({ path: join(share, 'og.jpg'), type: 'jpeg', quality: 90 });
await browser.close();
server.close();

if (!(bottom <= 630)) throw new Error(`the names end at ${bottom}px, below the card`);
console.log('og.jpg', Math.round(statSync(join(share, 'og.jpg')).size / 1024), 'KB');
