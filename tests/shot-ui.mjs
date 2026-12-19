// UI 截图：把各个静态界面在指定视口下拍下来，用于阶段前后对比
import { launch } from './lib/browser.mjs';
import { startServer } from './lib/server.mjs';

const server = await startServer();
const browser = await launch();
const W = Number(process.env.W || 915);
const H = Number(process.env.H || 412);
const TAG = process.env.TAG || 'B';
const FX = process.env.FX || '';
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const scenes = {
  menu: async () => {},
  select: async (p) => { await p.evaluate(() => document.getElementById('playBtn').click()); },
  settings: async (p) => { await p.evaluate(() => document.getElementById('settingsBtn').click()); },
  help: async (p) => { await p.evaluate(() => document.getElementById('helpBtn').click()); },
  levelup: async (p) => {
    await p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.god(); D.xp(4000); });
  },
  shop: async (p) => {
    await p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.god(); D.coins(220); D.skipWave(); D.step(3); });
  },
  battle: async (p) => {
    await p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.god(); D.gotoWave(12); D.step(180); });
  },
  paused: async (p) => {
    await p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.god(); D.step(60); D.pause(); });
  },
  result: async (p) => {
    await p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.step(150); D.hurt(99999); D.step(2); });
  },
  confirm: async (p) => {
    await p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.coins(200); D.skipWave(); D.step(3); D.buy(0); });
  },
  gain: async (p) => {
    await p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.xp(4000); D.choose(0); });
  },
};

const only = process.env.ONLY ? process.env.ONLY.split(',') : Object.keys(scenes);
for (const name of only) {
  const p = await browser.newPage({ width: W, height: H, dpr: 1 });
  const errs = [];
  p.onError((e) => errs.push(String(e.message || e)));
  await p.goto(`${server.url}/index.html?debug=1&seed=4242`);
  if (FX) await p.evaluate((fx) => { document.body.dataset.fx = fx; }, FX);
  await scenes[name](p);
  await sleep(420);
  const file = `tests/.artifacts/${TAG}-${name}-${W}x${H}${FX ? '-fx' + FX : ''}.png`;
  await p.screenshot(file);
  console.log(file, errs.slice(0, 2));
  await p.close();
}
await browser.close();
await server.close();
