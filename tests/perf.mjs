// 性能基准：在 ?debug 下用 __STARFALL__.bench() 量 update+render 的每帧耗时。
// 场景 A：第 15 波、约 200 个敌人、god 模式、武器清空（只看敌人 + 网格 + 背景成本）。
// 场景 B：第 15 波、正常构筑、打了 10 秒（含子弹、掉落、粒子）。
// 两个场景都在 1280x720 / dpr1 下测，场景 A 额外在 4x CPU 节流下测一次。
//
// 用法：node tests/perf.mjs            # 测 index.html
//       PERF_TARGET=xxx.html node tests/perf.mjs   # 测别的工作树副本，用于改动前后对比
import path from 'node:path';
import fs from 'node:fs';
import { launch } from './lib/browser.mjs';
import { startServer } from './lib/server.mjs';

const TARGET = process.env.PERF_TARGET || 'index.html';
const OUT = path.resolve('tests/.artifacts/perf.json');
const viewport = { width: 1280, height: 720, dpr: 1 };

const server = await startServer();
const browser = await launch();
const results = { target: TARGET, driver: browser.driver, viewport, runs: [] };
let errors = [];

async function open(throttle = 1) {
  const p = await browser.newPage(viewport);
  p.onError((e) => errors.push(String(e.message || e)));
  await p.goto(`${server.url}/${TARGET}?debug=1&seed=4242`);
  if (throttle !== 1) {
    const cdp = await p.createCDPSession();
    await cdp.send('Emulation.setCPUThrottlingRate', { rate: throttle });
  }
  return p;
}

async function horde(p) {
  return p.evaluate(() => {
    const D = window.__STARFALL__;
    D.start('voyager', 'normal');
    D.god();
    D.gotoWave(15);
    D.setTime(60);
    D.raw.p.weapons.length = 0; // 不杀怪，让场上攒够数量
    let steps = 0;
    while (D.raw.enemies.length < 200 && steps < 14000) {
      D.setTime(60); // 卡住倒计时，只攒怪不结束波次
      D.step(30);
      steps += 30;
    }
    return { enemies: D.raw.enemies.length, steps };
  });
}

async function battle(p) {
  return p.evaluate(() => {
    const D = window.__STARFALL__;
    D.start('voyager', 'normal');
    D.god();
    D.gotoWave(15);
    D.setTime(60);
    D.coins(400);
    D.step(600);
    return { enemies: D.raw.enemies.length, bullets: D.raw.bullets.length, drops: D.raw.drops.length };
  });
}

async function shopIdle(p) {
  await p.evaluate(() => {
    const D = window.__STARFALL__;
    D.start('voyager', 'normal');
    D.god();
    D.skipWave();
    D.step(3);
  });
  await new Promise((r) => setTimeout(r, 900));
  const state = await p.evaluate(() => window.__STARFALL__.raw.state);
  const a = await p.evaluate(() => window.__STARFALL__.paints());
  await new Promise((r) => setTimeout(r, 2000));
  const b = await p.evaluate(() => window.__STARFALL__.paints());
  return { state, paintsPerSecond: Math.round(((b - a) / 2) * 10) / 10 };
}

try {
  for (const [name, scene, throttle] of [
    ['horde200', horde, 1],
    ['horde200@4x', horde, 4],
    ['battle15', battle, 1],
    ['battle15@4x', battle, 4],
  ]) {
    const p = await open(throttle);
    const setup = await scene(p);
    await p.evaluate(() => window.__STARFALL__.bench(30)); // 预热，丢掉首次分配
    const bench = await p.evaluate(() => window.__STARFALL__.bench(150));
    results.runs.push({ name, throttle, setup, ...bench });
    await p.close();
  }
  // 商店静止时的重绘次数：A2（非战斗界面降帧）的核心指标
  const sp = await open(1);
  const idle = await shopIdle(sp);
  results.runs.push({ name: 'shopIdle', setup: idle, avg: null, p50: null, p95: null, max: null, slow: 0 });
  await sp.close();
} finally {
  await browser.close();
  await server.close();
}

results.errors = errors;
fs.mkdirSync(path.dirname(OUT), { recursive: true });
fs.writeFileSync(OUT, JSON.stringify(results, null, 2));

const pad = (s, n) => String(s).padEnd(n);
console.log(`${TARGET}  视口 ${viewport.width}x${viewport.height}@${viewport.dpr}x  driver=${browser.driver}`);
console.log(pad('场景', 14) + pad('敌人', 6) + pad('子弹', 6) + pad('p50 ms', 8) + pad('p95 ms', 8) + pad('avg ms', 8) + '其它');
for (const r of results.runs) {
  const extra = r.name === 'shopIdle'
    ? `state=${r.setup.state} 重绘=${r.setup.paintsPerSecond}/s`
    : `slow=${r.slow}`;
  console.log(pad(r.name, 14) + pad(r.setup.enemies ?? '-', 6) + pad(r.setup.bullets ?? '-', 6) + pad(r.p50 ?? '-', 8) + pad(r.p95 ?? '-', 8) + pad(r.avg ?? '-', 8) + extra);
}
if (errors.length) {
  console.error('页面报错：', errors);
  process.exitCode = 1;
}
console.log(`数据：${OUT}`);
