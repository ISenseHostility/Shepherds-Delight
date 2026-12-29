#!/usr/bin/env node
/*
 * Renders every branding image from the HTML sources in ./src: animated ones to GIF, still ones to PNG.
 *
 *   node render.js            render everything
 *   node render.js header     render only outputs whose path contains "header"
 *
 * Needs Playwright with Chromium: npm install && npx playwright install chromium
 */
const path = require('path');
const fs = require('fs');
const { chromium } = require('playwright');
const { PNG } = require('pngjs');
const { GIFEncoder } = require('gifenc');

const ROOT = __dirname;
const REPO = path.resolve(ROOT, '..');

// File, title, icon and the weather in the strip on the right.
const headers = [
  ['about', 'About', 'sheep', 'sun'],
  ['features', 'Features', 'star', 'rain'],
  ['how-it-works', 'How it works', 'rack', 'storm'],
  ['foods', 'Foods', 'steak', 'snow'],
  ['installation', 'Installation', 'arrow', 'sun'],
  ['compatibility', 'Compatibility', 'puzzle', 'rain'],
  ['modpacks', 'For modpacks', 'scroll', 'snow'],
  ['faq', 'FAQ', 'question', 'storm'],
  ['building', 'Building from source', 'hammer', 'sun'],
  ['support', 'Support', 'bubble', 'night'],
];

const badges = [
  ['curseforge', 'platform', { platform: 'curseforge' }],
  ['github', 'platform', { platform: 'github' }],
  ['fabric', 'loader', { loader: 'fabric' }],
  ['forge', 'loader', { loader: 'forge' }],
  ['neoforge', 'loader', { loader: 'neoforge' }],
  ['requires-farmers-delight', 'requires', { name: "Farmer's Delight" }],
  ['minecraft', 'minecraft', { versions: '1.20.1 · 1.21.1 · 26.x' }],
];

// Every item gets a 64 px icon for the tables in the README and on the CurseForge page, straight from its in-game texture.
const TEXTURES = path.join(REPO, 'common/src/main/resources/assets/shepherdsdelight/textures');
const items = fs.readdirSync(path.join(TEXTURES, 'item')).filter((f) => f.endsWith('.png')).map((f) => f.slice(0, -4));
const weathers = fs.readdirSync(path.join(TEXTURES, 'gui/weather')).filter((f) => f.endsWith('.png')).map((f) => f.slice(0, -4));

const jobs = [
  { page: 'icon.html', out: 'icon.gif' },
  { page: 'icon.html', query: { still: 1 }, out: 'icon.png' },
  { page: 'icon.html', query: { still: 1, scale: 5 }, out: '../common/src/main/resources/shepherdsdelight.png' },
  { page: 'banner.html', out: 'banner.gif' },
  { page: 'banner.html', query: { still: 14 }, out: 'banner.png' },
  { page: 'how-it-works.html', out: 'how-it-works.gif' },
  { page: 'footer.html', out: 'footer.gif' },
  ...headers.map(([file, title, icon, weather]) => ({ page: 'header.html', query: { title, icon, weather }, out: `headers/${file}.gif` })),
  ...badges.map(([file, kind, q]) => ({ page: 'badge.html', query: { kind, ...q }, out: `badges/${file}.gif` })),
  { page: 'item.html', query: { rack: 1 }, out: 'items/weather_rack.png' },
  ...items.map((item) => ({ page: 'item.html', query: { texture: 'item/' + item }, out: `items/${item}.png` })),
  ...weathers.map((weather) => ({ page: 'item.html', query: { texture: 'gui/weather/' + weather }, out: `weather/${weather}.png` })),
];

/**
 * Writes RGBA frames as a GIF. All frames share one palette, pixels that didn't change since the last frame are left
 * transparent (which is what keeps the files small), and frames that didn't change at all just last longer.
 */
function writeGif(file, frames, width, height, delay) {
  const pixels = frames.map((f) => new Uint32Array(f.buffer, f.byteOffset, f.byteLength / 4));
  const CLEAR = 0;
  const seen = new Map();
  pixels.forEach((p) => p.forEach((v) => { if (v >>> 24 >= 128) seen.set(v & 0xffffff, (seen.get(v & 0xffffff) || 0) + 1); }));
  const colors = [...seen.entries()].sort((a, b) => b[1] - a[1]).map(([v]) => v);
  const rgb = (v) => [v & 255, (v >> 8) & 255, (v >> 16) & 255];
  const palette = [[0, 0, 0], ...colors.slice(0, 255).map(rgb)];
  // Text edges can push the count past 255. The rarest colours then use the closest one that made it.
  const index = new Map(colors.slice(0, 255).map((v, i) => [v, i + 1]));
  colors.slice(255).forEach((v) => {
    const [r, g, b] = rgb(v);
    let best = 1, dist = Infinity;
    for (let i = 1; i < palette.length; i++) {
      const d = (palette[i][0] - r) ** 2 + (palette[i][1] - g) ** 2 + (palette[i][2] - b) ** 2;
      if (d < dist) { dist = d; best = i; }
    }
    index.set(v, best);
  });

  const mapped = pixels.map((p) => Uint8Array.from(p, (v) => (v >>> 24 >= 128 ? index.get(v & 0xffffff) : CLEAR)));
  const shown = [];
  mapped.forEach((m, i) => {
    if (i && m.every((v, j) => v === mapped[i - 1][j])) shown[shown.length - 1].delay += delay;
    else shown.push({ m, prev: i ? mapped[i - 1] : null, delay });
  });

  const gif = GIFEncoder();
  shown.forEach(({ m, prev, delay: time }, i) => {
    const data = prev ? m.map((v, j) => (v === prev[j] ? CLEAR : v)) : m;
    gif.writeFrame(data, width, height, { palette: i ? undefined : palette, delay: time, repeat: 0, transparent: true, transparentIndex: CLEAR, dispose: 1 });
  });
  gif.finish();
  fs.writeFileSync(file, gif.bytes());
  return `${shown.length} frames, ${colors.length} colours`;
}

(async () => {
  const filter = process.argv[2];
  const todo = jobs.filter((j) => !filter || j.out.includes(filter));
  // File access lets the pages read the mod's own textures from common/.
  const browser = await chromium.launch({ args: ['--allow-file-access-from-files'] });
  let failed = false;

  async function work() {
    const page = await browser.newPage({ viewport: { width: 1700, height: 700 }, deviceScaleFactor: 1 });
    page.on('pageerror', (e) => { failed = true; console.error('page error:', e.message); });
    page.on('console', (m) => { if (m.type() === 'error') { failed = true; console.error('console:', m.text()); } });
    for (let job; (job = todo.shift());) {
      const url = new URL('file://' + path.join(ROOT, 'src', job.page));
      for (const [k, v] of Object.entries(job.query || {})) url.searchParams.set(k, v);
      await page.goto(url.href);
      await page.waitForSelector('body[data-ready="1"]', { timeout: 15000 });
      const out = path.resolve(ROOT, job.out);
      fs.mkdirSync(path.dirname(out), { recursive: true });
      const { frames, delay } = await page.evaluate(() => ({ frames: animation.frames, delay: animation.delay }));
      const box = await page.locator('#art').boundingBox();
      const clip = { x: Math.round(box.x), y: Math.round(box.y), width: Math.round(box.width), height: Math.round(box.height) };
      if (out.endsWith('.png')) {
        await page.screenshot({ path: out, clip, omitBackground: true });
        console.log('rendered', path.relative(REPO, out));
        continue;
      }
      const shots = [];
      for (let i = 0; i < frames; i++) {
        await page.evaluate((n) => animation.draw(n), i);
        shots.push(PNG.sync.read(await page.screenshot({ clip, omitBackground: true })).data);
      }
      const info = writeGif(out, shots, clip.width, clip.height, delay);
      console.log('rendered', path.relative(REPO, out), `(${info}, ${Math.round(fs.statSync(out).size / 1024)} KB)`);
    }
  }

  await Promise.all(Array.from({ length: Math.min(3, todo.length) }, work));
  await browser.close();
  if (failed) process.exit(1);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
