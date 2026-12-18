// 稀有度流光对照图：把四个稀有度的卡并排渲染（用真实类名与标记结构）
import { launch } from './lib/browser.mjs';
import { startServer } from './lib/server.mjs';

const server = await startServer();
const browser = await launch();
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const TAG = process.env.TAG || 'D';
const W = Number(process.env.W || 915);
const H = Number(process.env.H || 412);
const p = await browser.newPage({ width: W, height: H, dpr: 1 });
const errs = [];
p.onError((e) => errs.push(String(e.message || e)));
await p.goto(`${server.url}/index.html?debug=1&seed=4242`);
await p.evaluate(() => {
  const D = window.__STARFALL__;
  D.start('voyager', 'normal');
  D.god();
  document.querySelectorAll('.screen').forEach((s) => s.classList.remove('active'));
  document.querySelector('#levelup').classList.add('active');
  const names = ['普通', '稀有', '史诗', '传说'];
  const descs = ['每波利息 +6%', '暴击率 +4%', '弹道 +1', '每波护盾 +2'];
  const grid = document.querySelector('#upgradeCards');
  grid.style.gridTemplateColumns = 'repeat(4,1fr)';
  grid.innerHTML = names
    .map((n, i) => `<div class="choice rr${i} glow-on"><i class="rfx"></i><div class="rarity r${i}">${n}强化</div><h3><span class="ico">◈</span>样品卡 ${i}</h3><p>${descs[i]}</p></div>`)
    .join('');
  document.querySelector('#levelQueue').textContent = '稀有度并排对照 · 普通 / 稀有 / 史诗 / 传说';
  D.raw.dirty = true;
});
await sleep(500);
const file = `tests/.artifacts/${TAG}-rarity-${W}x${H}.png`;
await p.screenshot(file);
const gate = await p.evaluate(() => ({
  glowing: document.querySelectorAll('#levelup .glow-on').length,
  rings: document.querySelectorAll('#levelup .rfx').length,
}));
console.log(file, JSON.stringify(gate), errs.slice(0, 2));
await p.close();
await browser.close();
await server.close();
