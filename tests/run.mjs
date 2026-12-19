// 回归测试主入口：node tests/run.mjs
// 覆盖桌面/手机两套输入、商店与武器流程、波次与 Boss 阶梯、掉落跨波保留、属性面板、
// 以及每轮改动新增的断言（空格暂停、F 全屏、Boss 狂暴、处决上限、样式括号、媒体查询）。
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { pathToFileURL, fileURLToPath } from 'node:url';
import { launch } from './lib/browser.mjs';
import { startServer } from './lib/server.mjs';
import { readSource } from './lib/source.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(HERE, '..');
const ART = path.join(HERE, '.artifacts');
fs.mkdirSync(ART, { recursive: true });
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const results = [];
const errors = [];
const check = (name, ok, detail) => {
  results.push({ name, ok: !!ok, detail });
  if (!ok) console.error('FAIL', name, JSON.stringify(detail));
};

const server = await startServer();
const site = server.url;
const indexHtml = readSource(ROOT);
const browser = await launch();
console.log('driver:', browser.driver);

try {
  // ---------- 源码级约束 ----------
  check('攻击摇杆代码已彻底移除', !/aimId|aimBase|aimKnob|input\.ax\b|input\.ay\b|#75aaff/.test(indexHtml));
  check('鼠标不参与瞄准', !/mouseActive|input\.mouseX|input\.mouseY/.test(indexHtml));
  check('escapeHTML 死代码已删除', !/escapeHTML/.test(indexHtml));
  check('screenToWorld 死代码已删除', !/screenToWorld/.test(indexHtml));
  check('G 初始对象带 boss 字段', /const G=\{state:'menu',run:null,p:null,boss:null/.test(indexHtml));
  check('版本号常量存在', /const VERSION='(\d+\.\d+\.\d+)'/.test(indexHtml), indexHtml.match(/const VERSION='[^']*'/)?.[0]);
  try {
    execFileSync(process.execPath, [path.join(HERE, 'check-style-braces.cjs')], { stdio: 'pipe' });
    check('样式块花括号配平', true);
  } catch (e) {
    check('样式块花括号配平', false, String(e.stdout || e.message).slice(0, 200));
  }
  check('已购卡片更淡、锁图标同步变灰', /\.shopitem\.sold\{opacity:\.45!important\}/.test(indexHtml) && /\.shopitem\.sold \.lockbtn\{opacity:\.3!important/.test(indexHtml));
  check('买不起的价格变灰', /\.price\.poor\{color:rgba\(214,226,244,\.34\)!important\}/.test(indexHtml) && /cost>G\.p\.coins\?' poor'/.test(indexHtml));
  check('升级弹窗去掉绿框', /#gainPop \.gaincard\{[^}]*border:1px solid rgba\(127,166,192,\.42\)/.test(indexHtml) && !/#gainPop \.gaincard\{[^}]*4ee0a8/i.test(indexHtml));
  check('远程怪弹点无白圈、尺寸未放大', /ctx\.shadowColor='#e0243f'/.test(indexHtml) && !/#ff5c78|#ff0a2e/.test(indexHtml));
  check('战斗区从顶部留白之下开始', /HUD_TOP=68/.test(indexHtml) && /view\.oy=top\+/.test(indexHtml));
  const hasSrc = (s) => indexHtml.includes(s);
  check('左侧芯片放大到 11px 并配 12px 图标', hasSrc('#hud .hudchips .chip svg{width:12px;height:12px') && hasSrc('#hud .hudchips .chip b{color:#fff!important;font-size:12px!important}') && hasSrc('#hud .hudchips .chip{background:rgba(8,10,16,.78)!important'));
  check('稀有度提亮且等级越高越亮', hasSrc('.r1{color:#5cb4f2!important}') && hasSrc('.r2{color:#c39bfb!important}') && hasSrc('.r3{color:#ffcf66!important}'));
  check('全屏按钮点击后变“退出全屏”', hasSrc('function syncFullBtn()') && hasSrc("addEventListener('fullscreenchange',syncFullBtn)") && hasSrc('退出全屏'));
  check('设置里有“退出本局”回到主菜单', hasSrc('id="quitRunBtn"') && hasSrc("askConfirm('退出本局'"));
  check('等级提升时右上角齿轮可点', hasSrc('#hud.raised{z-index:35}') && hasSrc("toggle('raised',state==='levelup')"));
  check('刷新费与商品价格同一套金/灰着色', hasSrc('`刷新 <span class="price${canPay?\'\':\' poor\'}">✦ ${cost}</span>`'));
  check('刷新余额不足走同样的红字提示', hasSrc("if(G.p.coins<cost){const rb=$('#rerollBtn')") && hasSrc("return toast('余额不足，请上转转',true)}"));
  check('按钮与提示条已上玻璃材质', hasSrc('backdrop-filter:blur(10px) saturate(1.35)') && hasSrc('inset 0 1px 0 rgba(245,245,243,.2)'));

  // ---------- 1.4.0 多文件 + 全界面液态玻璃 ----------
  check('液态玻璃套件以独立文件引入并桥接到面板（真实 WebGL 折射）', hasSrc('<script src="js/vendor/lg-kit.js">') && hasSrc('window.LiquidGlass') && hasSrc('data-glass-host') && hasSrc('lg-glass-shell'));
  check('官方 kit 自带的 70k Tailwind 表已删除，只留 shell 需要的样式', !hasSrc('tailwindcss v4') && hasSrc('.lg-glass-shell>div') && hasSrc('.lg-glass-shell canvas'));
  check('提示条保持分层半透明但不压全屏模糊', hasSrc('#toast .tmsg{background') && !hasSrc('backdrop-filter:blur(14px) saturate(1.4)'));
  check('开关/分段/滑杆全部换成玻璃小组件', hasSrc('.gl-sw{') && hasSrc('.gl-seg{') && hasSrc('.gl-range{') && hasSrc('LGUI.enhance($(\'#modalPanel\'))'));
  check('低特效档关掉全部玻璃模糊', hasSrc('body[data-fx="low"] .panel,body[data-fx="low"] .hero,body[data-fx="low"] .shopitem') && hasSrc('{backdrop-filter:none;-webkit-backdrop-filter:none}'));

  // ---------- 桌面主流程 ----------
  const page = await browser.newPage({ width: 1280, height: 720 });
  page.onError((e) => errors.push('desktop: ' + e.message));
  page.onConsole((m) => {
    if (m.type === 'error' && !m.text.includes('favicon')) errors.push('console: ' + m.text);
  });
  await page.goto(`${site}/?debug=1&seed=123`);
  await page.screenshot(path.join(ART, 'shot-menu.png'));

  const version = await page.evaluate(() => {
    const D = window.__STARFALL__;
    return { snap: D.snapshot().version, dom: document.querySelector('#verText').textContent };
  });
  check('页面上的版本号与常量一致', version.dom === 'v' + version.snap && /^v\d+\.\d+\.\d+$/.test(version.dom), version);

  await page.evaluate(() => {
    const D = window.__STARFALL__, G = D.raw;
    D.start('voyager', 'normal');
    D.god(true);
    G.enemies = [];
    G.p.x = 800;
    G.p.y = 260;
  });
  await page.mouseMove(640, 700);
  const mouseAim = await page.evaluate(() => {
    const D = window.__STARFALL__, G = D.raw;
    const b = D.spawnBoss('boss1');
    D.step(20);
    const p = G.p, exp = Math.atan2(b.y - p.y, b.x - p.x);
    let d = Math.abs(p.lastAim - exp);
    if (d > Math.PI) d = Math.PI * 2 - d;
    return { aim: +p.lastAim.toFixed(3), exp: +exp.toFixed(3), diff: +d.toFixed(3) };
  });
  check('鼠标位置不再影响枪口，只打最近敌人', mouseAim.diff < 0.6, mouseAim);

  const flow = await page.evaluate(async () => {
    const D = window.__STARFALL__, out = [], sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    const check = (name, ok, detail) => out.push({ name, ok: !!ok, detail });
    const snap = () => D.snapshot(), G = D.raw;
    const settle = () => sleep(220);
    const until = async (fn, ms = 1500) => { const t0 = Date.now(); while (Date.now() - t0 < ms) { if (fn()) return true; await sleep(40); } return false; };
    async function toShop() {
      for (let i = 0; i < 60; i++) {
        const st = snap().state;
        if (st === 'shop') return true;
        if (st === 'levelup') { await levels(); continue; }
        if (st === 'playing') D.skipWave();
        await sleep(50);
      }
      return snap().state === 'shop';
    }
    async function clearWave() {
      for (let i = 0; i < 12 && snap().state === 'playing'; i++) {
        D.killAll(); await until(() => snap().state !== 'playing', 600);
        if (snap().state === 'levelup') await levels();
      }
      while (snap().state === 'levelup') await levels();
      return snap().state;
    }
    async function levels() {
      for (let i = 0; i < 100 && snap().state === 'levelup'; i++) { D.choose(0); await sleep(5); if (D.gainOpen()) D.gainClose(); await sleep(5); }
    }
    check('debug 接口可用', !!D);
    const c = snap().content;
    check('内容数量', c.heroes === 6 && c.weapons === 12 && c.items >= 40 && c.upgrades >= 20 && c.enemies === 10, c);

    D.start('voyager', 'normal'); D.god(true); await sleep(1500);
    check('战斗在推进', snap().time > 1 && (snap().enemies > 0 || snap().kills > 0), snap());

    // 空格暂停 / 继续
    const stateNow = () => D.raw.state;
    const press = (key) => { document.dispatchEvent(new KeyboardEvent('keydown', { code: key, bubbles: true })); };
    press('Space'); await sleep(80);
    const afterSpace = stateNow();
    press('Space'); await sleep(80);
    const afterSpace2 = stateNow();
    check('空格切换暂停与继续', afterSpace === 'paused' && afterSpace2 === 'playing', { afterSpace, afterSpace2 });

    D.pause(); const t1 = snap().time; await sleep(300);
    check('暂停冻结模拟', snap().time === t1, { before: t1, after: snap().time });
    D.resume(); await sleep(400);
    check('继续推进模拟', snap().time > t1);

    const oldLevel = snap().level; D.xp(90); await settle();
    check('经验触发升级', snap().state === 'levelup' && snap().pendingLevels > 0, snap());
    await levels();
    check('连续升级全部结算', snap().state === 'playing' && snap().pendingLevels === 0 && snap().level > oldLevel, snap());

    D.skipWave(); await settle(); await levels();
    check('第 1 波进入商店', snap().state === 'shop' && snap().wave === 1, snap());
    D.coins(10000);

    const beforeReroll = G.p.coins, oldOffers = G.shop.offers.slice();
    D.reroll();
    check('刷新扣费并换商品', G.p.coins < beforeReroll && G.shop.offers.some((o, i) => o.ref.id !== oldOffers[i].ref.id), { coins: G.p.coins });
    document.querySelector('[data-lock="1"]').click();
    const lockedId = G.shop.offers[1].ref.id, lockedCost = G.shop.offers[1].cost;
    check('单件锁定只锁自己', G.shop.offers[1].locked === true && G.shop.offers.filter((o) => o.locked).length === 1 && !document.querySelector('#lockBtn'), G.shop.offers.map((o) => !!o.locked));
    const keepId = G.shop.offers[2].ref.id;
    document.querySelector('[data-lock="2"]').click(); D.reroll();
    check('刷新保留锁定格', G.shop.offers[2].ref.id === keepId && G.shop.offers[2].locked === true, { slot2: G.shop.offers[2].ref.id, keepId });
    document.querySelector('[data-lock="0"]').click(); document.querySelector('[data-lock="3"]').click();
    const coinsAll = G.p.coins; D.reroll();
    check('全锁时不允许刷新', G.p.coins === coinsAll && G.shop.offers.every((o) => o.locked), { coins: G.p.coins });
    document.querySelector('[data-lock="0"]').click(); document.querySelector('[data-lock="3"]').click(); document.querySelector('[data-lock="2"]').click();

    D.next(); await settle();
    check('进入下一波', snap().state === 'playing' && snap().wave === 2, snap());
    D.skipWave(); await settle(); await levels();
    check('锁定跨波保留', snap().state === 'shop' && G.shop.offers[1] && G.shop.offers[1].ref.id === lockedId && G.shop.offers[1].locked === true && G.shop.offers[1].cost === lockedCost && G.shop.offers.filter((o) => o.locked).length === 1, G.shop.offers.map((o) => [o.ref.id, o.locked]));
    D.next(); await settle(); D.skipWave(); await settle(); await levels();
    check('再下一波仍然锁定', snap().state === 'shop' && G.shop.offers[1] && G.shop.offers[1].ref.id === lockedId && G.shop.offers[1].locked === true, G.shop.offers.map((o) => [o.ref.id, o.locked]));
    document.querySelector('[data-lock="1"]').click();
    check('解锁清掉标记', G.shop.offers[1].locked === false);

    D.coins(10000);
    const coinsBefore = G.p.coins, first = G.shop.offers[0];
    D.buy(0);
    check('商店购买生效', first.sold && G.p.coins < coinsBefore, { kind: first.kind, coins: G.p.coins });

    let wi = -1;
    for (let n = 0; n < 20; n++) { wi = G.shop.offers.findIndex((o) => !o.sold && o.kind === 'weapon' && o.tier < 3); if (wi >= 0) break; D.reroll(); }
    if (wi >= 0) {
      const o = G.shop.offers[wi], tier = o.tier;
      G.p.weapons = [{ id: o.ref.id, tier, cooldown: 0, angle: 0 }];
      D.buy(wi);
      check('同名同阶默认不自动合成', G.p.weapons.length === 2 && G.p.weapons[1].tier === tier, G.p.weapons);
      const btn = document.querySelector('#shopInventory [data-merge]');
      check('成对时出现手动合成按钮', !!btn && document.querySelectorAll('#shopInventory .mergebtn').length === 2);
      if (btn) { btn.click(); await sleep(20); D.cfOk(); await sleep(30); }
      check('手动合成就地升阶', G.p.weapons.length === 1 && G.p.weapons[0].id === o.ref.id && G.p.weapons[0].tier === tier + 1, G.p.weapons);
      check('没有第二把时合成按钮消失', !document.querySelector('#shopInventory [data-merge]'));
      G.shop.offers[wi].sold = false;
      G.p.weapons = [{ id: o.ref.id, tier: o.tier, cooldown: 0, angle: 0 }, ...['pulse', 'smg', 'shotgun', 'rail', 'rocket', 'flame'].filter((id) => id !== o.ref.id).slice(0, 5).map((id) => ({ id, tier: 0, cooldown: 0, angle: 0 }))];
      const coinsFull = G.p.coins; D.buy(wi);
      check('武器槽满后重复武器自动合成', G.p.weapons.length === 6 && G.p.weapons.filter((w) => w.id === o.ref.id && w.tier === o.tier + 1).length === 1 && G.p.coins < coinsFull, G.p.weapons);
    } else check('同名同阶默认不自动合成', false, '没有武器商品');

    const ids = ['pulse', 'smg', 'shotgun', 'rail', 'rocket', 'flame'];
    G.p.weapons = ids.map((id) => ({ id, tier: 0, cooldown: 0, angle: 0 }));
    let fullOffer = -1;
    for (let n = 0; n < 20; n++) { fullOffer = G.shop.offers.findIndex((o) => !o.sold && o.kind === 'weapon' && !ids.includes(o.ref.id)); if (fullOffer >= 0) break; D.reroll(); }
    if (fullOffer >= 0) {
      const o = G.shop.offers[fullOffer], coins = G.p.coins;
      D.buy(fullOffer);
      check('六把武器上限', G.p.weapons.length === 6 && G.p.coins === coins && !o.sold);
    } else check('六把武器上限', false, '没有新品种武器');

    const recycleCoins = G.p.coins; D.recycle(0);
    check('武器回收生效', G.p.weapons.length === 5 && G.p.coins > recycleCoins);

    for (let wave = 4; wave <= 9; wave++) {
      D.next(); await settle();
      check('第 ' + wave + ' 波开始', snap().state === 'playing' && snap().wave === wave);
      D.skipWave(); await toShop();
      check('第 ' + wave + ' 波商店', snap().state === 'shop' && snap().wave === wave, snap().state);
    }
    D.next(); await until(() => snap().state === 'playing' && G.enemies.some((e) => e.boss), 4000);
    check('第 10 波大 Boss', snap().state === 'playing' && snap().wave === 10 && G.enemies.some((e) => e.boss), snap());
    await clearWave();
    check('第 10 波结束进商店', snap().state === 'shop' && snap().wave === 10, snap());
    for (let wave = 11; wave <= 19; wave++) {
      D.next(); await until(() => snap().state === 'playing', 1500); await toShop();
      if (snap().state !== 'shop' || snap().wave !== wave) { check('第 ' + wave + ' 波循环', false, snap()); break; }
    }
    D.next(); await until(() => snap().state === 'playing' && snap().wave === 20 && G.enemies.some((e) => e.boss), 6000);
    check('第 20 波终极 Boss', snap().state === 'playing' && snap().wave === 20 && G.enemies.some((e) => e.boss), snap());
    await clearWave();
    for (let i = 0; i < 8 && snap().state !== 'result'; i++) { D.killAll(); await until(() => snap().state === 'result', 400); }
    check('20 波通关结算', snap().state === 'result' && document.querySelector('#resultTitle').textContent.includes('恢复'), snap());

    document.querySelector('#endlessBtn').click(); await settle();
    check('无尽模式继承构筑', snap().state === 'playing' && snap().wave === 21 && G.run.endless && G.p.weapons.length > 0, snap());
    D.skipWave(); await settle(); await levels();
    for (let i = 0; i < 40 && !(snap().state === 'playing' && snap().wave === 22); i++) {
      if (snap().state === 'levelup') await levels();
      else if (snap().state === 'shop') D.next();
      await sleep(80);
    }
    check('无尽第 22 波', snap().state === 'playing' && snap().wave === 22, snap());

    D.god(false); G.p.invuln = 0; G.p.hp = 1; G.p.dodge = 0; G.p.shield = 0; D.hurt(10000); await settle();
    check('死亡进入结算', snap().state === 'result' && snap().hp === 0, snap());
    document.querySelector('#retryBtn').click(); await settle();
    check('重开完全重置', snap().state === 'playing' && snap().wave === 1 && snap().coins === 0 && snap().level === 1 && snap().weapons.length === 1 && Object.keys(snap().items).length === 0, snap());

    for (const hero of ['voyager', 'bastion', 'swift', 'lucky', 'berserker', 'engineer']) {
      D.start(hero, 'normal'); await sleep(20);
      check('角色 ' + hero + ' 可用', snap().state === 'playing' && snap().weapons.length === 1);
    }

    D.start('voyager', 'normal'); D.god(true); await sleep(120);
    G.p.hp = Math.max(1, Math.round(G.p.maxHp * 0.2));
    check('波末前不是满血', G.p.hp < G.p.maxHp, { hp: G.p.hp, maxHp: G.p.maxHp });
    D.skipWave(); await settle(); await levels();
    check('进商店前回满血', snap().state === 'shop' && G.p.hp === G.p.maxHp, { hp: G.p.hp, maxHp: G.p.maxHp });
    G.p.hp = Math.max(1, Math.round(G.p.maxHp * 0.3)); D.next(); await settle();
    check('每波开局满血', snap().state === 'playing' && snap().hp === snap().maxHp, { hp: snap().hp, maxHp: snap().maxHp });
    return out;
  });
  results.push(...flow);
  await page.screenshot(path.join(ART, 'shot-gameplay.png'));

  // ---------- 掉落跨波保留 ----------
  const dropFlow = await page.evaluate(async () => {
    const D = window.__STARFALL__, G = D.raw, out = [], sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    const check = (name, ok, detail) => out.push({ name, ok: !!ok, detail });
    const levels = async () => { for (let i = 0; i < 100 && G.state === 'levelup'; i++) { D.choose(0); await sleep(5); if (D.gainOpen()) D.gainClose(); await sleep(5); } };
    D.start('voyager', 'normal'); D.god(true); await sleep(120);
    const spot = { x: G.p.x + 320, y: G.p.y + 190 };
    G.drops.push({ type: 'shard', x: spot.x, y: spot.y, value: 7, r: 9, vx: 0, vy: 0, taken: false });
    D.skipWave(); await sleep(200); await levels();
    check('波末未领取掉落不自动进账', G.state === 'shop' && G.drops.length === 1 && G.drops[0].value === 7, { state: G.state, drops: G.drops.length });
    const before = { x: +G.drops[0]?.x?.toFixed(1), y: +G.drops[0]?.y?.toFixed(1) };
    D.next(); await sleep(260);
    check('掉落原地留到下一波', G.drops.length === 1 && G.drops[0] && Math.hypot(G.drops[0].x - before.x, G.drops[0].y - before.y) < 2, { before, now: G.drops[0] && { x: +G.drops[0].x.toFixed(1), y: +G.drops[0].y.toFixed(1) } });
    D.skipWave(); await sleep(200); await levels(); D.next(); await sleep(220);
    check('第三波仍然保留', G.drops.length === 1 && G.drops[0].value === 7, { drops: G.drops.length });
    const coins1 = G.p.coins; G.p.x = G.drops[0].x; G.p.y = G.drops[0].y; await sleep(300);
    check('碰到才领取', G.drops.length === 0 && G.p.coins > coins1, { drops: G.drops.length, coins: G.p.coins, coins1 });
    D.skipWave(); await sleep(200); await levels();
    check('清空后商店里没有残留', G.drops.length === 0, { drops: G.drops.length, state: G.state });
    return out;
  });
  results.push(...dropFlow);

  // ---------- 波次阶梯、Boss、属性面板、微光 ----------
  const specFlow = await page.evaluate(async () => {
    const D = window.__STARFALL__, G = D.raw, out = [], sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    const check = (name, ok, detail) => out.push({ name, ok: !!ok, detail });
    const levels = async () => { for (let i = 0; i < 100 && G.state === 'levelup'; i++) { D.choose(0); await sleep(5); if (D.gainOpen()) D.gainClose(); await sleep(5); } };
    const s2 = D.waves(2), s16 = D.waves(16), s21 = D.waves(21), s41 = D.waves(41);
    check('血量随波次增长', s16.hp > s2.hp && s21.hp > s16.hp && s41.hp > s21.hp * 3, { s2, s16, s21, s41 });
    check('无尽每波 1.18 倍', Math.abs(s21.hp - (1 + 19 * .13) * 1.18) < .002 && Math.abs(s41.hp - (1 + 19 * .13) * Math.pow(1.18, 21)) < .05, { s21: s21.hp, s41: s41.hp });
    const dscale = D.difficulty();
    check('难度系数已加强', dscale.normal.hp === 1.1 && dscale.normal.spawn === 1 && dscale.hard.hp === 1.55 && dscale.hard.damage === 1.45 && dscale.story.hp === .65, { normal: dscale.normal, hard: dscale.hard });
    const sawDef = D.weaponDefs().find((w) => w.id === 'saw');
    check('星环锯是暖金色', sawDef && sawDef.color === '#e2d4b7', sawDef);
    check('5/10/20 波 Boss 安排', D.waves(5).mini && !D.waves(5).boss && D.waves(10).boss && !D.waves(10).mini && D.waves(20).boss && D.waves(25).mini && D.waves(30).boss);

    D.start('voyager', 'normal'); D.god(true); await sleep(150);
    D.gotoWave(5); await sleep(280);
    const mini = G.enemies.find((e) => e.mini);
    check('第 5 波小首领', !!mini, mini && { kind: mini.kind, hp: Math.round(mini.maxHp) });
    D.skipWave(); await sleep(240); await levels();
    check('小首领不卡波次', G.state === 'shop', G.state);
    D.next(); await sleep(220); D.gotoWave(10);
    for (let i = 0; i < 30 && !G.enemies.some((e) => e.boss && e.kind === 'boss1'); i++) await sleep(50);
    check('第 10 波星骸督军', G.enemies.some((e) => e.boss && e.kind === 'boss1'));
    D.gotoWave(20);
    for (let i = 0; i < 30 && !G.enemies.some((e) => e.boss && e.kind === 'boss2'); i++) await sleep(50);
    check('第 20 波虚空母体', G.enemies.some((e) => e.boss && e.kind === 'boss2'));
    D.gotoWave(30);
    for (let i = 0; i < 30 && !G.enemies.some((e) => e.boss && e.kind === 'boss1'); i++) await sleep(50);
    check('无尽第 30 波大 Boss', G.enemies.some((e) => e.boss && e.kind === 'boss1'));
    D.gotoWave(40); await sleep(280);
    check('无尽第 40 波终极 Boss', G.enemies.some((e) => e.boss && e.kind === 'boss2'));

    // Boss 狂暴：速度与冲锋 ×1.3、射击冷却 ×0.77
    const boss = G.enemies.find((e) => e.boss);
    const trial = (enrage, setup) => {
      G.enemies = [boss]; G.run.enrage = enrage;
      boss.x = 420; boss.y = 260; boss.mode = 'move'; boss.modeTime = 0;
      boss.specialCd = 999; boss.shootCd = 999; boss.touchCd = 999;
      setup && setup(boss);
      D.step(1);
      return { d: +Math.hypot(boss.x - 420, boss.y - 260).toFixed(3), shoot: +boss.shootCd.toFixed(2) };
    };
    const m0 = trial(false), m1 = trial(true);
    const c0 = trial(false, (e) => { e.mode = 'charge'; e.modeTime = 9; e.vx = 1; e.vy = 0; });
    const c1 = trial(true, (e) => { e.mode = 'charge'; e.modeTime = 9; e.vx = 1; e.vy = 0; });
    const sc0 = trial(false, (e) => { e.shootCd = 0; e.specialCd = 999; });
    const sc1 = trial(true, (e) => { e.shootCd = 0; e.specialCd = 999; });
    G.run.enrage = false;
    check('狂暴让 Boss 移动快 1.3 倍', Math.abs(m1.d / m0.d - 1.3) < .02, { plain: m0.d, rage: m1.d });
    check('狂暴让冲锋快 1.3 倍', Math.abs(c1.d / c0.d - 1.3) < .02, { plain: c0.d, rage: c1.d });
    check('狂暴缩短 Boss 射击冷却', Math.abs(sc1.shoot - 3.2 * .77) < .02 && sc0.shoot > sc1.shoot, { plain: sc0.shoot, rage: sc1.shoot });

    // 处决阈值上限 30%
    for (let i = 0; i < 12; i++) D.mods({ execute: .06 });
    const exRow = D.stats().find((r) => r[0] === '处决阈值');
    check('处决阈值封顶 30%', G.p.execute === .3 && /上限/.test(exRow[1]), { execute: G.p.execute, row: exRow });

    // 暴击率上限 80%
    for (let i = 0; i < 30; i++) D.mods({ crit: .05 });
    const crRow = D.stats().find((r) => r[0] === '暴击率');
    check('暴击率封顶 80%', Math.abs(G.p.crit - .8) < 1e-9 && /80%/.test(crRow[1]) && /上限/.test(crRow[1]), { crit: G.p.crit, row: crRow });

    D.gotoWave(1); await sleep(80); D.skipWave(); await sleep(240); await levels();
    const rows = document.querySelectorAll('#shop .statpanel .statrow').length;
    const txt = document.querySelector('#shop .statpanel .statlist').textContent;
    check('商店左侧列出全部属性', rows === 23 && /生命/.test(txt) && /暴击率/.test(txt) && /处决阈值/.test(txt) && /首领伤害/.test(txt) && /移动速度/.test(txt) && !/移速加成|等级|击杀|范围 \/ 爆炸|每秒恢复/.test(txt), { rows });
    D.next(); // 离场过渡 280ms；软件渲染下玻璃层会拖慢帧节奏，改成轮询确认
    for (let i = 0; i < 40 && (getComputedStyle(document.querySelector('#shop')).visibility !== 'hidden' || getComputedStyle(document.querySelector('#paused')).visibility !== 'hidden'); i++) await sleep(60);
    check('战斗中不显示属性面板', getComputedStyle(document.querySelector('#shop')).visibility === 'hidden' && getComputedStyle(document.querySelector('#paused')).visibility === 'hidden');
    D.pause(); await sleep(100);
    const prow = document.querySelectorAll('#paused .statpanel .statrow').length;
    check('暂停左侧列出属性', prow === 23 && getComputedStyle(document.querySelector('#paused')).display !== 'none', { prow });
    D.resume(); await sleep(80);
    check('战斗界面没有武器条', !document.querySelector('#weapons'));

    G.p.weapons = [{ id: 'pulse', tier: 0, cooldown: 0, angle: 0 }, { id: 'pulse', tier: 0, cooldown: 0, angle: 0 }, { id: 'smg', tier: 0, cooldown: 0, angle: 0 }];
    D.skipWave(); await sleep(280); await levels(); D.coins(1200); await sleep(20);
    let inv = [...document.querySelectorAll('#shopInventory .invitem')];
    check('可合成的槽位有微光', inv.length === 3 && inv.filter((c) => c.classList.contains('mergeable')).length === 2, inv.map((c) => c.className));
    const gm = document.querySelector('#shopInventory .mergeable');
    const ga = gm ? getComputedStyle(gm).borderColor : '';
    check('可合成槽位用静态描边高亮（不再呼吸）', /132, 217, 184/.test(ga), ga);
    G.p.weapons = [{ id: 'pulse', tier: 0, cooldown: 0, angle: 0 }, { id: 'smg', tier: 0, cooldown: 0, angle: 0 }];
    D.coins(0); await sleep(20);
    inv = [...document.querySelectorAll('#shopInventory .invitem')];
    check('没有同名时微光消失', inv.length === 2 && !inv.some((c) => c.classList.contains('mergeable')), inv.map((c) => c.className));
    return out;
  });
  results.push(...specFlow);

  // ---------- 商店界面细节 ----------
  const uiFlow = await page.evaluate(async () => {
    const D = window.__STARFALL__, G = D.raw, out = [], sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    const check = (name, ok, detail) => out.push({ name, ok: !!ok, detail });
    const levels = async () => { for (let i = 0; i < 100 && G.state === 'levelup'; i++) { D.choose(0); await sleep(5); if (D.gainOpen()) D.gainClose(); await sleep(5); } };
    D.start('voyager', 'normal'); D.god(true); await sleep(140);
    D.xp(40);
    for (let i = 0; i < 24 && !(G.state === 'levelup' && document.querySelector('#upgradeCards .choice')); i++) await sleep(50);
    const firstCard = document.querySelector('#upgradeCards .choice h3');
    if (G.state === 'levelup' && firstCard) {
      const nm = (firstCard.lastChild.textContent || '').trim();
      firstCard.click(); await sleep(80);
      const gp = document.querySelector('#gainPop');
      check('选完升级弹出获得提示', gp.classList.contains('active') && /已获得/.test(gp.textContent) && gp.textContent.includes(nm), { nm, txt: gp.textContent.slice(0, 50) });
      D.gainClose(); await sleep(70);
    } else check('选完升级弹出获得提示', false, '没有升级卡');
    await levels();
    D.skipWave(); await sleep(300); await levels(); D.coins(900);
    check('商店已打开', G.state === 'shop', G.state);
    const sc = document.querySelector('.shophead .shopcoins');
    const h2r = document.querySelector('.shophead h2').getBoundingClientRect();
    const scr = sc ? sc.getBoundingClientRect() : null;
    const pr = document.querySelector('#shop .panel').getBoundingClientRect();
    const gr = document.querySelector('#shopSettingsBtn').getBoundingClientRect();
    check('星屑在标题行右侧、设置按钮更靠右', !!document.querySelector('.shophead #shopCoins') && !document.querySelector('#shop .shopfoot #shopCoins') && scr && Math.abs((scr.top + scr.bottom) / 2 - (h2r.top + h2r.bottom) / 2) < 14 && scr.right <= gr.left && (pr.right - gr.right) < 46, { coinRight: scr && Math.round(scr.right), gearRight: Math.round(gr.right), panelRight: Math.round(pr.right) });
    const card = document.querySelector('#shopGrid .shopitem'), h3 = card.querySelector('h3');
    check('图标在名字前面', h3 && h3.querySelector('.ico') && h3.firstElementChild.classList.contains('ico'), h3 && h3.innerHTML.slice(0, 80));
    const txt = () => document.querySelector('#rerollBtn').textContent;
    check('首次刷新 3', /3/.test(txt()), txt());
    D.reroll(); await sleep(20);
    check('第二次刷新 4 而不是 5', /4/.test(txt()), txt());
    const priceOf = () => document.querySelector('#rerollBtn .price');
    const priceColor = () => { const e = priceOf(); return e ? getComputedStyle(e).color : ''; };
    check('买得起时刷新费是商品同款金色', priceOf() && !priceOf().classList.contains('poor') && priceColor() === 'rgb(244, 203, 140)', { c: priceColor(), t: txt() });
    D.coins(1 - G.p.coins); await sleep(120);
    check('买不起时刷新费与买不起商品同为灰色', !!priceOf()?.classList.contains('poor') && priceColor() === 'rgba(214, 226, 244, 0.34)' && !document.querySelector('#rerollBtn').disabled, { c: priceColor(), t: txt(), dis: document.querySelector('#rerollBtn').disabled });
    const coinsBefore = G.p.coins, offersBefore = G.shop.offers.map((o) => o && o.ref.id).join('|');
    document.querySelector('#rerollBtn').click(); await sleep(90);
    const tnode = [...document.querySelectorAll('#toast .tmsg')].pop();
    check('余额不足点刷新弹出红字“余额不足，请上转转”且不扣费', !!tnode && tnode.textContent === '余额不足，请上转转' && tnode.classList.contains('bad') && G.p.coins === coinsBefore && G.shop.offers.map((o) => o && o.ref.id).join('|') === offersBefore, { t: tnode && tnode.textContent, coins: G.p.coins });
    D.coins(900 - G.p.coins); await sleep(120);
    check('余额恢复后刷新费变回金色', priceOf() && !priceOf().classList.contains('poor') && priceColor() === 'rgb(244, 203, 140)', { c: priceColor() });
    G.p.damagePct = .25; G.p.speedPct = -.12; G.p.damageTaken = .1; D.coins(0); await sleep(20);
    const row = (n) => [...document.querySelectorAll('#shop .statpanel .statrow')].find((r) => r.querySelector('span').textContent === n);
    const col = (n) => { const b = row(n)?.querySelector('b'); return b ? getComputedStyle(b).color : ''; };
    check('正数属性显示红色', row('伤害')?.querySelector('b').classList.contains('pos') && col('伤害') === 'rgb(255, 132, 148)', { cls: row('伤害')?.querySelector('b').className, c: col('伤害') });
    check('移动速度数值为正也显示红色', row('移动速度')?.querySelector('b').classList.contains('pos') && col('移动速度') === 'rgb(255, 132, 148)', { c: col('移动速度'), t: row('移动速度')?.textContent });
    G.p.damagePct = -.25; D.coins(0); await sleep(120);
    check('负数属性显示绿色', row('伤害')?.querySelector('b').classList.contains('neg') && col('伤害') === 'rgb(127, 215, 182)', { c: col('伤害'), t: row('伤害')?.textContent });
    check('移速合并成一行', !row('移速加成') && /^\d+/.test(row('移动速度')?.textContent.replace('移动速度', '') || ''));
    G.p.damagePct = 0; G.p.speedPct = 0; G.p.damageTaken = 0;
    G.p.weapons = ['pulse', 'smg', 'shotgun', 'rail'].map((id) => ({ id, tier: 0, cooldown: 0, angle: 0 }));
    D.coins(0); await sleep(30);
    const grid = document.querySelector('#shopInventory');
    check('武器库三列', getComputedStyle(grid).gridTemplateColumns.split(' ').filter(Boolean).length === 3, getComputedStyle(grid).gridTemplateColumns);
    const metaTxt = document.querySelector('#shopInventory .invmeta').textContent.trim();
    check('武器槽只写基础伤害', /^基础伤害 \d+$/.test(metaTxt), metaTxt);
    check('血条中间不再显示数字', !document.querySelector('#hpText') && !document.querySelector('#hud .hpbar .hpnum'));
    const tops = [...document.querySelectorAll('#shopInventory .invitem')].map((e) => Math.round(e.getBoundingClientRect().top));
    check('第四把武器换行', tops.length === 4 && Math.max(tops[0], tops[1], tops[2]) - Math.min(tops[0], tops[1], tops[2]) < 2 && tops[3] > tops[0] + 4, tops);
    G.p.weapons = [{ id: 'pulse', tier: 0, cooldown: 0, angle: 0 }, { id: 'pulse', tier: 0, cooldown: 0, angle: 0 }, { id: 'smg', tier: 0, cooldown: 0, angle: 0 }];
    D.coins(0); await sleep(20); D.coins(1500);
    const acts = document.querySelector('#shopInventory .invitem .invacts'), abtn = [...acts.querySelectorAll('button')];
    check('合成与回收同一行且留间隔', abtn.length === 2 && abtn[0].classList.contains('mergebtn') && Math.abs(abtn[0].getBoundingClientRect().top - abtn[1].getBoundingClientRect().top) < 2 && (abtn[1].getBoundingClientRect().left - abtn[0].getBoundingClientRect().right) >= 6, { n: abtn.length });
    check('回收按钮写“转转回收”并自带收益', /^转转回收 \+\d+$/.test(abtn[1].textContent), abtn[1].textContent);
    check('按钮够宽', abtn.every((b) => b.getBoundingClientRect().width >= 60), abtn.map((b) => Math.round(b.getBoundingClientRect().width)));
    document.querySelector('#shopInventory .mergebtn').click(); await sleep(30);
    check('合成弹确认框', document.querySelector('#confirm').classList.contains('active'));
    D.cfCancel(); await sleep(30);
    check('取消后两把都还在', document.querySelector('#confirm').classList.contains('active') === false && G.p.weapons.length === 3, G.p.weapons.length);
    document.querySelector('#shopInventory .mergebtn').click(); await sleep(30); D.cfOk(); await sleep(40);
    check('确认后升阶', G.p.weapons.length === 2 && G.p.weapons[0].tier === 1, G.p.weapons);
    const coinsPre = G.p.coins;
    document.querySelector('#shopInventory [data-recycle]').click(); await sleep(30);
    check('回收弹确认框', document.querySelector('#confirm').classList.contains('active'));
    D.cfCancel(); await sleep(30);
    check('取消回收不扣武器', G.p.weapons.length === 2 && G.p.coins === coinsPre, { n: G.p.weapons.length });
    document.querySelector('#shopInventory [data-recycle]').click(); await sleep(30); D.cfOk(); await sleep(40);
    check('确认回收退钱', G.p.weapons.length === 1 && G.p.coins > coinsPre, { n: G.p.weapons.length, coins: G.p.coins });
    document.querySelector('#pauseSettingsBtn').click(); await sleep(30);
    const mp = document.querySelector('#modalPanel');
    check('瞄准设置已移除、换成移动摇杆', !document.querySelector('#aimInput') && !!document.querySelector('#stickInput') && /移动摇杆/.test(mp.textContent));
    const sel = document.querySelector('#stickInput');
    check('摇杆模式为浮动/固定', [...sel.options].map((o) => o.value).join(',') === 'float,fixed');
    sel.value = 'fixed'; sel.dispatchEvent(new Event('change')); await sleep(40);
    const ss1 = D.stickState();
    check('选固定后打开选址层', ss1.open === true, ss1);
    const el = document.querySelector('#stickSetup');
    el.dispatchEvent(new PointerEvent('pointerdown', { clientX: 318, clientY: 252, bubbles: true, pointerId: 7, pointerType: 'touch' }));
    el.dispatchEvent(new PointerEvent('pointerup', { clientX: 318, clientY: 252, bubbles: true, pointerId: 7, pointerType: 'touch' }));
    await sleep(30); document.querySelector('#ssOk').click(); await sleep(40);
    const ss2 = D.stickState();
    check('选址结果本局有效', Math.abs(ss2.pos.x - 318) < 3 && Math.abs(ss2.pos.y - 252) < 3 && ss2.open === false, ss2);
    check('选址后回到商店', G.state === 'shop', G.state);
    D.stick('float', null); await sleep(20);
    check('可以切回浮动摇杆', D.stickState().mode === 'float');
    return out;
  });
  results.push(...uiFlow);

  // ---------- 属性面板分组折叠 ----------
  const groups = await page.evaluate(async () => {
    const D = window.__STARFALL__, G = D.raw, sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    const out = [], check = (name, ok, detail) => out.push({ name, ok: !!ok, detail });
    if (G.state !== 'shop') { D.skipWave(); await sleep(300); }
    const panel = document.querySelector('#shop .statpanel');
    const heads = [...panel.querySelectorAll('.statghead')].map((b) => b.dataset.gtoggle);
    check('属性面板分成三组', heads.join(',') === '生存,输出,收益', heads);
    const openGroups = () => [...panel.querySelectorAll('.statgroup.open')].map((g) => g.dataset.group);
    check('默认只展开生存组', openGroups().join(',') === '生存', openGroups());
    const visibleRows = () => [...panel.querySelectorAll('.statrow')].filter((r) => r.getClientRects().length > 0).length;
    const before = visibleRows();
    panel.querySelector('.statghead[data-gtoggle="输出"]').click();
    await sleep(30);
    check('点组头展开输出组', openGroups().includes('输出') && visibleRows() > before, { before, after: visibleRows(), open: openGroups() });
    check('折叠只是隐藏，DOM 仍保留 23 行', panel.querySelectorAll('.statrow').length === 23, panel.querySelectorAll('.statrow').length);
    panel.querySelector('.statghead[data-gtoggle="输出"]').click();
    await sleep(30);
    check('再点一次收起输出组', !openGroups().includes('输出') && visibleRows() === before, openGroups());
    return out;
  });
  results.push(...groups);

  // ---------- 摇杆位置持久化 ----------
  const stk = await browser.newPage({ width: 1280, height: 720 });
  stk.onError((e) => errors.push('stick: ' + e.message));
  stk.onConsole((m) => { if (m.type === 'error' && !m.text.includes('favicon')) errors.push('stick console: ' + m.text); });
  await stk.goto(`${site}/?debug=1&seed=11`);
  const stkSaved = await stk.evaluate(() => {
    const D = window.__STARFALL__;
    const ret = D.stick('fixed', { x: 300, y: 260 });
    const raw = JSON.parse(localStorage.getItem('starfall.settings.v1') || '{}');
    return { ret, saved: raw.stickPos, mode: raw.stick };
  });
  check('选址后写进 localStorage', stkSaved.saved && stkSaved.saved.nx > 0 && stkSaved.saved.nx < 1 && stkSaved.saved.ny > 0 && stkSaved.saved.ny < 1 && stkSaved.mode === 'fixed', stkSaved);
  await stk.goto(`${site}/?debug=1&seed=11`);
  const stkRestored = await stk.evaluate(() => __STARFALL__.stickState());
  check('重开页面沿用固定位置', stkRestored.mode === 'fixed' && stkRestored.pos && Math.abs(stkRestored.pos.x - 300) < 3 && Math.abs(stkRestored.pos.y - 260) < 3, stkRestored);
  await stk.setViewport({ width: 800, height: 450 });
  await sleep(200);
  let stkScaled = await stk.evaluate(() => __STARFALL__.stickState());
  for (let i = 0; i < 25 && !(stkScaled.pos && Math.abs(stkScaled.pos.x - 300 * 800 / 1280) < 10); i++) { await sleep(80); stkScaled = await stk.evaluate(() => __STARFALL__.stickState()); }
  check('窗口缩放后位置按比例跟随', stkScaled.pos && Math.abs(stkScaled.pos.x - 300 * 800 / 1280) < 10 && Math.abs(stkScaled.pos.y - 260 * 450 / 720) < 10, stkScaled);
  const stkReset = await stk.evaluate(async () => {
    const D = window.__STARFALL__;
    D.stickSetup();
    document.querySelector('#ssDefault').click();
    await new Promise((r) => setTimeout(r, 40));
    const raw = JSON.parse(localStorage.getItem('starfall.settings.v1') || '{}');
    return { pos: D.stickState().pos, saved: raw.stickPos, mode: raw.stick };
  });
  check('恢复默认会清掉存档', stkReset.pos === null && stkReset.saved == null && stkReset.mode === 'fixed', stkReset);
  await stk.evaluate(() => {
    const raw = JSON.parse(localStorage.getItem('starfall.settings.v1') || '{}');
    raw.stickPos = { nx: 5, ny: 'x' };
    localStorage.setItem('starfall.settings.v1', JSON.stringify(raw));
  });
  await stk.goto(`${site}/?debug=1&seed=11`);
  const stkBad = await stk.evaluate(() => __STARFALL__.stickState());
  check('坏存档不会把摇杆塞到屏幕外', stkBad.pos === null, stkBad);
  await stk.close();

  // ---------- 手柄（打桩 navigator.getGamepads） ----------
  const padPage = await browser.newPage({ width: 1280, height: 720 });
  padPage.onError((e) => errors.push('pad: ' + e.message));
  padPage.onConsole((m) => { if (m.type === 'error' && !m.text.includes('favicon')) errors.push('pad console: ' + m.text); });
  await padPage.goto(`${site}/?debug=1&seed=13`);
  await padPage.bringToFront(); // 手柄靠 rAF 里每帧的 padTick 清按下沿，页面被后台节流会漏掉松手
  const padFlow = await padPage.evaluate(async () => {
    const D = window.__STARFALL__, G = D.raw, sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    // 手柄按下沿由主循环里的 padTick 清除，所以“松手后”必须真的等到至少一帧跑过
    const frame = () => new Promise((r) => requestAnimationFrame(() => r()));
    const out = [], check = (name, ok, detail) => out.push({ name, ok: !!ok, detail });
    const mkPad = () => ({ id: 'fake-pad', index: 0, connected: true, mapping: 'standard', axes: [0, 0, 0, 0], buttons: Array.from({ length: 17 }, () => ({ pressed: false, value: 0 })) });
    const padState = { list: [] };
    navigator.getGamepads = () => padState.list;
    padState.list = [mkPad()];
    D.start('voyager', 'normal'); D.god(true);
    await sleep(120);
    const conn = D.padState();
    check('插上手柄即被识别', conn.connected === true && conn.vec.active === false, conn);
    // 左摇杆推向右
    padState.list[0].axes[0] = 1;
    const before = { x: G.p.x, y: G.p.y };
    D.step(60);
    const after = { x: G.p.x, y: G.p.y };
    check('左摇杆推右让人物右移', after.x - before.x > 40 && Math.abs(after.y - before.y) < 8, { before, after, vec: D.padState().vec });
    // 松开摇杆，恢复键盘/触屏
    padState.list[0].axes[0] = 0;
    D.step(10);
    check('松开摇杆停止手柄移动', D.padState().vec.active === false);
    // Start 暂停 / 继续
    padState.list[0].buttons[9].pressed = true;
    D.padTick();
    await frame();
    const pausedNow = G.state;
    padState.list[0].buttons[9].pressed = false;
    await frame(); await frame();
    padState.list[0].buttons[9].pressed = true;
    D.padTick();
    await frame();
    const resumedNow = G.state;
    padState.list[0].buttons[9].pressed = false;
    await frame();
    check('手柄 Start 能暂停并继续', pausedNow === 'paused' && resumedNow === 'playing', { pausedNow, resumedNow });
    // 十字键右
    padState.list[0].buttons[15] = { pressed: true, value: 1 };
    const bx = G.p.x;
    D.step(40);
    check('十字键也能移动', G.p.x - bx > 20, { dx: +(G.p.x - bx).toFixed(1) });
    padState.list[0].buttons[15] = { pressed: false, value: 0 };
    // 拔掉手柄：不报错、不卡住
    padState.list = [null];
    const off = D.padState();
    D.step(30);
    check('手柄断开不报错也不卡住', off.connected === false && G.state === 'playing', { off, state: G.state });
    return out;
  });
  results.push(...padFlow);
  await padPage.close();
  await page.bringToFront();

  await page.evaluate(async () => { const D = window.__STARFALL__; D.start('lucky', 'normal'); D.god(true); D.skipWave(); await new Promise((r) => setTimeout(r, 150)); D.coins(500); });
  await page.screenshot(path.join(ART, 'shot-shop.png'));

  // ---------- 小屏与媒体查询 ----------
  const small = await browser.newPage({ width: 667, height: 375 });
  small.onError((e) => errors.push('small: ' + e.message));
  await small.goto(`${site}/?debug=1&seed=7`);
  await small.evaluate(async () => {
    const D = window.__STARFALL__; D.start('voyager', 'normal'); D.god(true);
    await new Promise((r) => setTimeout(r, 150)); D.skipWave();
    // 慢机器上一帧可能要 100ms+，这里死等到真的进商店，顺手清掉升级/获得弹窗
    for (let i = 0; i < 120 && D.raw.state !== 'shop'; i++) {
      if (D.gainOpen()) D.gainClose(); else if (D.raw.state === 'levelup') D.choose(0);
      await new Promise((r) => setTimeout(r, 50));
    }
    for (let i = 0; i < 20; i++) {
      if (D.gainOpen()) D.gainClose(); else if (D.raw.state === 'levelup') D.choose(0); else break;
      await new Promise((r) => setTimeout(r, 50));
    }
  });
  const smallMetrics = await small.evaluate(() => {
    const panel = document.querySelector('#shop .panel'), g = document.querySelector('.shopgrid');
    const pr = panel.getBoundingClientRect();
    return {
      state: __STARFALL__.raw.state,
      cols: getComputedStyle(g).gridTemplateColumns.split(' ').filter(Boolean).length,
      panelBottom: Math.round(pr.bottom),
      scrollable: getComputedStyle(panel).overflowY,
      vh: innerHeight,
    };
  });
  check('矮横屏商店整体收在视口内（内部可滚）', smallMetrics.state === 'shop' && smallMetrics.panelBottom <= smallMetrics.vh && smallMetrics.scrollable === 'auto', smallMetrics);
  const allOpen = await small.evaluate(async () => {
    // 每次点击都会重渲染面板，旧节点会失效，所以每次都重新找还没展开的组
    for (let i = 0; i < 8; i++) {
      const closed = document.querySelector('#shop .statgroup:not(.open) .statghead');
      if (!closed) break;
      closed.click();
      await new Promise((r) => setTimeout(r, 30));
    }
    await new Promise((r) => setTimeout(r, 80));
    const p = document.querySelector('#shop .panel');
    return {
      groups: document.querySelectorAll('#shop .statgroup.open').length,
      panelBottom: Math.round(p.getBoundingClientRect().bottom),
      footSticky: getComputedStyle(document.querySelector('.shopfoot')).position,
      vh: innerHeight,
    };
  });
  check('三组全展开后矮横屏仍不溢出', allOpen.groups === 3 && allOpen.panelBottom <= allOpen.vh, allOpen);
  await small.screenshot(path.join(ART, 'shot-small-shop.png'));
  await small.setViewport({ width: 700, height: 900 });
  await small.evaluate(() => new Promise((r) => setTimeout(r, 220)));
  const wide = await small.evaluate(() => getComputedStyle(document.querySelector('.shopgrid')).gridTemplateColumns.split(' ').filter(Boolean).length);
  check('窄高屏走两列布局（媒体查询生效）', wide === 2, { cols: wide });
  await small.close();

  // ---------- 手机触屏 ----------
  const mobile = await browser.newPage({ width: 844, height: 390, dpr: 2, mobile: true, touch: true });
  mobile.onError((e) => errors.push('mobile: ' + e.message));
  await mobile.goto(`${site}/?debug=1&seed=456`);
  await mobile.bringToFront();
  await mobile.evaluate(() => { __STARFALL__.start('swift', 'normal'); __STARFALL__.god(true); });
  await sleep(500);
  const mBefore = await mobile.evaluate(() => ({ x: __STARFALL__.raw.p.x, y: __STARFALL__.raw.p.y }));
  const cdp = await mobile.createCDPSession();
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x: 740, y: 280, id: 2 }] });
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: [{ x: 700, y: 225, id: 2 }] });
  await sleep(420);
  const rightOnly = await mobile.evaluate(() => ({ x: __STARFALL__.raw.p.x, y: __STARFALL__.raw.p.y }));
  check('右半屏触摸不再驱动任何东西', Math.hypot(rightOnly.x - mBefore.x, rightOnly.y - mBefore.y) < 1.5, { mBefore, rightOnly });
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchCancel', touchPoints: [] }); await sleep(90);
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x: 100, y: 280, id: 1 }] });
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: [{ x: 152, y: 280, id: 1 }] });
  await sleep(620);
  const mAfter = await mobile.evaluate(() => ({ x: __STARFALL__.raw.p.x, y: __STARFALL__.raw.p.y, state: __STARFALL__.raw.state }));
  check('单指移动摇杆生效', Math.hypot(mAfter.x - mBefore.x, mAfter.y - mBefore.y) > 20, { mBefore, mAfter });
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchCancel', touchPoints: [] }); await sleep(100);
  const stop1 = await mobile.evaluate(() => ({ x: __STARFALL__.raw.p.x, y: __STARFALL__.raw.p.y }));
  await sleep(300);
  const stop2 = await mobile.evaluate(() => ({ x: __STARFALL__.raw.p.x, y: __STARFALL__.raw.p.y }));
  check('抬手立即停下', Math.hypot(stop2.x - stop1.x, stop2.y - stop1.y) < 1, { stop1, stop2 });

  await mobile.evaluate(() => { __STARFALL__.stick('fixed', { x: 140, y: 300 }); __STARFALL__.start('swift', 'normal'); __STARFALL__.god(true); });
  await sleep(420);
  const f0 = await mobile.evaluate(() => ({ x: __STARFALL__.raw.p.x, y: __STARFALL__.raw.p.y }));
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x: 400, y: 300, id: 5 }] });
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: [{ x: 400, y: 372, id: 5 }] });
  await sleep(420);
  const f1 = await mobile.evaluate(() => ({ x: __STARFALL__.raw.p.x, y: __STARFALL__.raw.p.y }));
  check('固定摇杆以保存位置为基准', f1.x - f0.x > 8 && f1.y > f0.y, { f0, f1 });
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchCancel', touchPoints: [] }); await sleep(140);
  await mobile.evaluate(() => { __STARFALL__.stick('float', null); });
  const f2 = await mobile.evaluate(() => ({ x: __STARFALL__.raw.p.x, y: __STARFALL__.raw.p.y }));
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x: 400, y: 300, id: 6 }] });
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: [{ x: 400, y: 372, id: 6 }] });
  await sleep(420);
  const f3 = await mobile.evaluate(() => ({ x: __STARFALL__.raw.p.x, y: __STARFALL__.raw.p.y }));
  check('浮动摇杆跟随手指', Math.abs(f3.x - f2.x) < 9 && f3.y - f2.y > 8, { f2, f3 });
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchCancel', touchPoints: [] }); await sleep(100);
  await mobile.screenshot(path.join(ART, 'shot-mobile.png'));
  await mobile.setViewport({ width: 390, height: 844, deviceScaleFactor: 2, isMobile: true, hasTouch: true });
  await sleep(300);
  const portrait = await mobile.evaluate(() => ({ state: __STARFALL__.raw.state, rotate: getComputedStyle(document.querySelector('#rotate')).display }));
  check('竖屏暂停并提示旋转', portrait.state === 'paused' && portrait.rotate === 'flex', portrait);
  await mobile.setViewport({ width: 844, height: 390, deviceScaleFactor: 2, isMobile: true, hasTouch: true });
  await sleep(250);
  await mobile.evaluate(() => __STARFALL__.resume());
  check('横屏可以继续', await mobile.evaluate(() => __STARFALL__.raw.state === 'playing'));
  await mobile.close();

  // ---------- 键盘：F 全屏 ----------
  const kb = await browser.newPage({ width: 1280, height: 720 });
  kb.onError((e) => errors.push('kb: ' + e.message));
  await kb.goto(`${site}/?debug=1&seed=5`);
  await kb.evaluate(() => { __STARFALL__.start('voyager', 'normal'); __STARFALL__.god(true); });
  await sleep(200);
  // 全屏是用户手势 API，headless 下偶尔会被吞掉：最多重试 3 次，每次按住等确认
  for (let i = 0; i < 3; i++) {
    await kb.keyboardPress('KeyF');
    for (let j = 0; j < 10; j++) { if (await kb.evaluate(() => !!document.fullscreenElement)) break; await sleep(60); }
    if (await kb.evaluate(() => !!document.fullscreenElement)) break;
  }
  const fs1 = await kb.evaluate(() => ({ fs: !!document.fullscreenElement, state: __STARFALL__.raw.state }));
  check('F 键进入全屏且不打断游戏', fs1.fs === true && fs1.state === 'playing', fs1);
  await kb.close();

  // ---------- 离线 file:// ----------
  const offline = await browser.newPage({ width: 1280, height: 720 });
  offline.onError((e) => errors.push('offline: ' + e.message));
  await offline.goto(pathToFileURL(path.join(ROOT, 'index.html')).href + '?debug=1&seed=9');
  check('file:// 下暴露游戏', (await offline.evaluate(() => typeof window.__STARFALL__)) === 'object');
  await offline.evaluate(() => { __STARFALL__.start(); __STARFALL__.god(true); });
  for (let i = 0; i < 20; i++) { if (await offline.evaluate(() => __STARFALL__.snapshot().time > 0)) break; await sleep(80); }
  check('file:// 下可以正常游玩', await offline.evaluate(() => __STARFALL__.snapshot().state === 'playing' && __STARFALL__.snapshot().time > 0));
  await offline.close();

  // ---------- 视觉与音频（1.2.0） ----------
  await page.bringToFront();
  await page.evaluate(() => { const D = __STARFALL__; D.start('voyager', 'normal'); D.god(true); });
  await sleep(900);
  const au = await page.evaluate(() => __STARFALL__.audio());
  check('音频上下文已建立并播放音乐', au.ctx === true && au.mus > 0.2 && au.step > 0, au);
  check('音效与音乐走各自音量', Math.abs(au.sfx - au.settings.volume) < 0.01 && Math.abs(au.mus - au.settings.music) < 0.02, au);
  await page.evaluate(() => __STARFALL__.pause());
  await sleep(700);
  const auPaused = await page.evaluate(() => __STARFALL__.audio());
  check('暂停时音乐淡出', auPaused.fade === 0 && auPaused.mus < 0.05, auPaused);
  await page.evaluate(() => __STARFALL__.resume());
  await sleep(700);
  const auResumed = await page.evaluate(() => __STARFALL__.audio());
  check('继续后音乐淡回', auResumed.fade === 1 && auResumed.mus > 0.2, auResumed);
  check('振荡器数量有上限', auResumed.osc <= 36, auResumed.osc);
  const visual = await page.evaluate(() => {
    const hud = document.querySelector('#hud');
    const icons = document.querySelectorAll('#icons symbol').length;
    const glass = getComputedStyle(document.querySelector('#shop .panel'));
    const hasSlots = !!document.querySelector('#wslots');
    return { icons, hudHasXp: !!document.querySelector('#hud .xpbar'), hasSlots,
      blur: glass.backdropFilter || glass.webkitBackdropFilter, lg: document.documentElement.dataset.lg,
      shells: document.querySelectorAll('.lg-glass-shell').length,
      heroTint: __STARFALL__.snapshot().state };
  });
  check('内联 SVG 图标齐备', visual.icons >= 20, visual.icons);
  check('战斗 HUD 使用新结构且没有武器条容器', visual.hudHasXp && !visual.hasSlots, visual);
  check('玻璃面板由 WebGL 层绘制而非 CSS 磨砂', visual.blur === 'none' && visual.lg === 'on', visual);
  await page.evaluate(() => { document.body.dataset.fx = 'low'; });
  await sleep(240);
  const fxLow = await page.evaluate(() => ({ shells: document.querySelectorAll('.lg-glass-shell').length, bg: getComputedStyle(document.querySelector('#shop .panel')).backgroundColor }));
  check('低特效下关闭玻璃层', fxLow.shells === 0, fxLow);
  await page.evaluate(() => { document.body.dataset.fx = 'high'; });

  // ---------- 1.2.2 商店、属性与体型 ----------
  await page.bringToFront();
  await page.evaluate(() => { const D = __STARFALL__; D.start('voyager', 'normal'); D.god(true); D.coins(600); D.skipWave(); D.step(3); });
  await sleep(400);
  const lockInfo = await page.evaluate(() => {
    document.querySelector('[data-lock="1"]').click();
    const card = document.querySelector('.shopitem[data-slot="1"]');
    const btn = card.querySelector('.lockbtn');
    const s = getComputedStyle(btn);
    return { on: btn.classList.contains('on'), shadow: s.boxShadow, bg: s.backgroundColor, border: getComputedStyle(card).borderTopColor };
  });
  check('锁定只高亮锁图标，卡片不加绿框', lockInfo.on && /132, 217, 184/.test(lockInfo.bg) && !/132, 217, 184/.test(lockInfo.border), lockInfo);

  const soldInfo = await page.evaluate(() => {
    const D = __STARFALL__;
    const idx = D.raw.shop.offers.findIndex((o) => o && !o.sold && o.cost <= D.raw.p.coins);
    D.buy(idx);
    const card = document.querySelector(`.shopitem[data-slot="${idx}"]`);
    return { idx, badge: getComputedStyle(card, '::after').content, fade: parseFloat(getComputedStyle(card.querySelector('h3')).opacity), label: card.querySelector('[data-buy]').textContent, lockOpacity: parseFloat(getComputedStyle(card.querySelector('.lockbtn')).opacity), lockFilter: getComputedStyle(card.querySelector('.lockbtn')).filter };
  });
  check('已购入商品改“卖完了～”并整体淡化', /卖完了/.test(soldInfo.badge) && soldInfo.fade < 0.6, soldInfo);
  check('已购商品的锁定图标一起变淡', soldInfo.lockOpacity < 0.45, { o: soldInfo.lockOpacity, f: soldInfo.lockFilter });

  const poorInfo = await page.evaluate(async () => {
    const D = __STARFALL__;
    D.raw.p.coins = 0;
    const idx = D.raw.shop.offers.findIndex((o) => o && !o.sold && o.cost > 0);
    const box = document.getElementById('toast');
    box.innerHTML = '';
    const click = () => document.querySelector(`[data-buy="${idx}"]`).click();
    click();
    const last = () => box.lastElementChild;
    const first = { n: box.children.length, text: last().textContent, show: last().classList.contains('show'), bad: last().classList.contains('bad'), color: getComputedStyle(last()).color };
    await new Promise((r) => setTimeout(r, 120));
    click();
    const second = { n: box.children.length, text: last().textContent };
    return { idx, first, second, disabled: document.querySelector(`[data-buy="${idx}"]`).disabled };
  });
  check('余额不足提示“请上转转”且为红色', poorInfo.first.text === '余额不足，请上转转' && poorInfo.first.show && poorInfo.first.bad && /255, 132, 148/.test(poorInfo.first.color) && poorInfo.disabled === false, poorInfo);
  check('连点余额不足会叠加成多条', poorInfo.second.n === poorInfo.first.n + 1, poorInfo);

  const stats = await page.evaluate(() => {
    const D = __STARFALL__;
    D.mods({ luck: 40, dodge: .6, execute: .3, regen: 1.2, damageTaken: .1 });
    D.mods({ luck: 40 });
    D.coins(1);
    const rows = [...document.querySelectorAll('#shop .statpanel .statrow')].map((r) => ({
      t: r.textContent.trim(), c: getComputedStyle(r.querySelector('b')).color, g: r.closest('.statgroup').dataset.group,
    }));
    return { rows, luck: rows.find((r) => r.t.startsWith('幸运')), hp: rows.find((r) => r.t.startsWith('最大生命')), regen: rows.find((r) => r.t.startsWith('每秒恢复')), taken: rows.find((r) => r.t.startsWith('承受伤害')) };
  });
  check('最大生命只显示单个数值并带每秒恢复', !!stats.hp && !/\d\s*\/\s*\d/.test(stats.hp.t) && /\+1\.2\/秒恢复/.test(stats.hp.t) && stats.hp.c === 'rgb(255, 132, 148)', stats.hp);
  check('每秒恢复不再单列一行', !stats.regen, stats.regen);
  check('承受伤害归入输出组', !!stats.taken && stats.taken.g === '输出', stats.taken);
  check('幸运按百分比显示并封顶金色', !!stats.luck && /75%/.test(stats.luck.t) && /已达上限/.test(stats.luck.t) && stats.luck.c === 'rgb(244, 203, 140)', stats.luck);

  const shopFilter = await page.evaluate(() => {
    const D = __STARFALL__;
    D.raw.p.coins = 99999;
    const luckOnly = D.names().items.includes('幸运芯片');
    // 前面几步可能锁过商品：全锁时刷新会被拒绝，网格保持原样会让这条断言假命中
    D.raw.shop.offers.forEach((o) => { if (o) o.locked = false; });
    const grid = document.getElementById('shopGrid');
    grid.textContent = '';
    let hits = 0, refreshed = 0;
    for (let i = 0; i < 40; i++) {
      const before = D.raw.shop.offers.map((o) => (o ? o.ref.name + o.cost : '')).join('|');
      D.reroll();
      const after = D.raw.shop.offers.map((o) => (o ? o.ref.name + o.cost : '')).join('|');
      if (after !== before) refreshed++;
      if (grid.textContent.includes('幸运芯片')) hits++;
    }
    return { hits, luckOnly, refreshed };
  });
  check('幸运满值后商店不再刷出纯幸运道具', shopFilter.luckOnly && shopFilter.hits === 0 && shopFilter.refreshed >= 20, shopFilter);

  const capped = await page.evaluate(async () => {
    const D = __STARFALL__;
    D.mods({ crit: 1, dodge: .6, luck: 40, execute: .3 });
    D.next();
    await new Promise((r) => setTimeout(r, 320));
    /* 封顶前摇出来的那一手是合法的（选项在封顶时就已生成），先消费掉再看后续重摇 */
    D.xp(99999);
    await new Promise((r) => setTimeout(r, 80));
    D.choose(0);
    await new Promise((r) => setTimeout(r, 60));
    const banned = ['幸运信号', '相位闪避', '弱点扫描', '终结演算'];
    const seen = [], hits = [];
    for (let i = 0; i < 22; i++) {
      D.xp(99999);
      await new Promise((r) => setTimeout(r, 60));
      const nm = [...document.querySelectorAll('#upgradeCards .choice h3')].map((h) => h.textContent.trim());
      seen.push(...nm);
      if (nm.some((t) => banned.some((b) => t.includes(b)))) hits.push({ i, crit: D.raw.p ? +D.raw.p.crit.toFixed(3) : null, luck: D.raw.p ? +D.raw.p.luck.toFixed(1) : null, st: D.raw.state, nm });
      D.choose(0);
      await new Promise((r) => setTimeout(r, 25));
    }
    return { bad: seen.filter((t) => banned.some((b) => t.includes(b))), n: seen.length, hits };
  });
  check('属性满值后升级不再出现该属性选项', capped.bad.length === 0 && capped.n > 20, capped);

  const areaGone = await page.evaluate(() => {
    const D = __STARFALL__;
    const n = D.names();
    const all = [...n.items, ...n.upgrades];
    return { banned: all.filter((x) => /裂变弹芯|扩容器/.test(x)), statRow: D.stats().some((r) => /范围 \/ 爆炸/.test(r[0])) };
  });
  check('“范围 / 爆炸”属性及其专属道具已移除', !areaGone.statRow && areaGone.banned.length === 0, areaGone);

  const names = await page.evaluate(() => __STARFALL__.names());
  check('磁轨步枪已改名磁轨98K', names.weapons.includes('磁轨98K') && !names.weapons.includes('磁轨步枪'), names.weapons.slice(3, 5));

  const rarity = await page.evaluate(() => {
    const mk = (cls) => { const d = document.createElement('div'); d.className = 'shopitem ' + cls; d.innerHTML = '<i class="rfx"></i>'; document.body.append(d); return d; };
    const a = mk('rr3 glow-on'); const b = mk('rr2 glow-on');
    const ra = a.querySelector('.rfx'), rb = b.querySelector('.rfx');
    const sweep = getComputedStyle(ra, '::after');
    const out = {
      dur: sweep.animationDuration, name: sweep.animationName,
      aAnim: getComputedStyle(ra).animationName, bAnim: getComputedStyle(rb).animationName,
      aRing: getComputedStyle(ra, '::before').animationName, bRing: getComputedStyle(rb, '::before').animationName,
      rcA: getComputedStyle(a).getPropertyValue('--rc').trim(), rcB: getComputedStyle(b).getPropertyValue('--rc').trim(),
    };
    a.remove(); b.remove();
    return out;
  });
  check('稀有度光效已全部移除：只有描边色', rarity.aAnim === 'none' && rarity.bAnim === 'none' && rarity.dur === '0s', rarity);
  check('紫黄描边仍可区分', rarity.rcA !== rarity.rcB, { rcA: rarity.rcA, rcB: rarity.rcB });

  // ---------- 1.2.3 排序、提示、HUD ----------
  await page.bringToFront();
  await page.evaluate(() => { const D = __STARFALL__; D.start('voyager', 'normal'); D.god(true); D.coins(900); D.skipWave(); D.step(3); });
  await sleep(380);
  const orderInfo = await page.evaluate(async () => {
    const D = __STARFALL__, G = D.raw, sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    G.p.weapons = [{ id: 'smg', tier: 1, cooldown: 0, angle: 0 }, { id: 'pulse', tier: 0, cooldown: 0, angle: 0 }, { id: 'rail', tier: 0, cooldown: 0, angle: 0 }, { id: 'flame', tier: 0, cooldown: 0, angle: 0 }];
    D.coins(0); await sleep(60);
    const rows = [...document.querySelectorAll('#shopInventory .invitem')].map((c) => ({
      tier: 'ⅠⅡⅢⅣ'.indexOf((c.querySelector('.invname').textContent.trim().match(/[ⅠⅡⅢⅣ]/) || ['Ⅰ'])[0]),
      dmg: +(c.querySelector('.invmeta').textContent.match(/\d+/) || [0])[0],
      name: c.querySelector('.invname').textContent.trim(),
    }));
    return { rows };
  });
  const rws = orderInfo.rows;
  const sortedOk = rws.every((r, i) => i === 0 || (rws[i - 1].tier > r.tier || (rws[i - 1].tier === r.tier && rws[i - 1].dmg >= r.dmg)));
  check('当前武器按等级降序、同级按伤害降序', rws.length === 4 && sortedOk && rws[0].tier === 1, rws);

  const slotOrder = await page.evaluate(async () => {
    const D = __STARFALL__, sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    D.next(); await sleep(420);
    return { wslots: document.querySelectorAll('#wslots').length, n: D.raw.p.weapons.length, state: D.raw.state };
  });
  check('战斗中不再显示武器条', slotOrder.state === 'playing' && slotOrder.wslots === 0 && slotOrder.n === 4, slotOrder);

  const hudInfo = await page.evaluate(() => {
    const D = __STARFALL__;
    const r = (el) => el.getBoundingClientRect();
    const hp = document.querySelector('#hud .hpbar'), xp = document.querySelector('#hud .xpbar');
    const chips = [...document.querySelectorAll('#hud .hudchips .chip')];
    const clock = r(document.querySelector('#hud .clock')), pb = r(document.querySelector('#pauseBtn'));
    return {
      hpw: Math.round(r(hp).width), xpw: Math.round(r(xp).width), hpH: Math.round(r(hp).height), xpH: Math.round(r(xp).height), hpBottom: Math.round(r(hp).bottom), xpTop: Math.round(r(xp).top), xpBottom: Math.round(r(xp).bottom),
      fill: getComputedStyle(document.querySelector('#hpFill')).backgroundImage, xf: getComputedStyle(document.querySelector('#xpFill')).backgroundImage,
      chips: chips.map((c) => c.textContent.replace(/\s+/g, '')),
      chipTop: Math.round(chips[0].getBoundingClientRect().top), chipLeft: Math.round(chips[0].getBoundingClientRect().left), hpLeft: Math.round(r(hp).left), pbBottom: Math.round(pb.bottom), pbRight: Math.round(pb.right), lvBottom: Math.round(r(document.querySelector('#levelText')).bottom),
      arenaTop: Math.round(68 + Math.max(0, ((innerHeight - 68) - 900 * Math.min(innerWidth / 1600, (innerHeight - 68) / 900)) / 2)),
      clockCx: Math.round((clock.left + clock.right) / 2), vw: innerWidth, clockTop: Math.round(clock.top),
      gear: !!document.querySelector('#pauseBtn use[href="#ic-gear"]'), impact: !document.querySelector('#hud [href="#ic-pause"]'),
      lvWeight: getComputedStyle(document.querySelector('#levelText')).fontWeight, lvSize: getComputedStyle(document.querySelector('#levelText')).fontSize,
      hasKill: !!document.querySelector('#killText'), hasObj: !!document.querySelector('#waveObj'),
      shieldHidden: document.querySelector('#chipShield') ? document.querySelector('#chipShield').hidden : null,
    };
  });
  check('血条与经验条等长且血条在上', hudInfo.hpw === hudInfo.xpw && hudInfo.hpw > 200 && hudInfo.hpBottom <= hudInfo.xpTop + 1, hudInfo);
  check('血条改红色、经验条亮蓝', /255, 95, 109/.test(hudInfo.fill) && /47, 125, 255/.test(hudInfo.xf), { fill: hudInfo.fill, xf: hudInfo.xf });
  check('血条更矮、经验条比血条更细', hudInfo.hpH <= 12 && hudInfo.xpH <= 8 && hudInfo.xpH < hudInfo.hpH, { hpH: hudInfo.hpH, xpH: hudInfo.xpH });
  check('芯片在左侧、竖排在等级数字下方', hudInfo.chipLeft <= hudInfo.hpLeft + 2 && hudInfo.chipTop >= hudInfo.lvBottom - 1, hudInfo);
  check('血条与经验条落在顶部留白里', hudInfo.xpBottom <= hudInfo.arenaTop, hudInfo);
  check('等级数字高亮放大', parseInt(hudInfo.lvWeight, 10) >= 700 && parseFloat(hudInfo.lvSize) >= 17, { w: hudInfo.lvWeight, s: hudInfo.lvSize });
  check('左上角三格：波次、星屑、护盾（无护盾时隐藏）', hudInfo.chips.length === 3 && /波次/.test(hudInfo.chips[0]) && /星屑/.test(hudInfo.chips[1]) && /护盾/.test(hudInfo.chips[2]) && hudInfo.shieldHidden && !hudInfo.hasKill && !hudInfo.hasObj, hudInfo);
  check('倒计时移到顶部中间、在经验条下方', Math.abs(hudInfo.clockCx - hudInfo.vw / 2) <= 4 && hudInfo.clockTop >= hudInfo.xpBottom, hudInfo);
  await page.evaluate(() => { const D = __STARFALL__; D.mods({ shield: 30 }); D.raw.p.shield = 18; D.step(1); }); await sleep(320);
  const shieldChip = await page.evaluate(() => { const c = document.querySelector('#chipShield'); return { hidden: c.hidden, text: document.querySelector('#shieldText').textContent }; });
  check('有护盾时芯片亮起并显示数值', shieldChip.hidden === false && shieldChip.text === '18', shieldChip);
  check('右上角按钮换成齿轮', hudInfo.gear && hudInfo.impact, { gear: hudInfo.gear, impact: hudInfo.impact });

  const gearEntry = await page.evaluate(async () => {
    const D = __STARFALL__, sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    const out = {};
    document.querySelector('#pauseBtn').click(); await sleep(60);
    out.byBtn = { state: D.raw.state, modal: document.querySelector('#modal').classList.contains('active') };
    document.querySelector('#closeModal').click(); await sleep(60);
    D.resume(); await sleep(60);
    D.skipWave();
    const t0 = performance.now();
    while (D.raw.state === 'playing' && performance.now() - t0 < 2500) await sleep(16);
    const shopBtn = document.querySelector('#shopSettingsBtn');
    out.shopBtn = { visible: !!shopBtn && shopBtn.getClientRects().length > 0, state: D.raw.state, er: D.raw.run.endRequested, wt: Math.round(D.raw.run.waveTime), waited: Math.round(performance.now() - t0) };
    shopBtn.click(); await sleep(60);
    out.shopModal = document.querySelector('#modal').classList.contains('active');
    document.querySelector('#closeModal').click(); await sleep(40);
    D.next(); await sleep(420);
    D.xp(9999);
    const tl = performance.now();
    while (D.raw.state !== 'levelup' && performance.now() - tl < 2500) await sleep(50);
    await sleep(80);
    const lvBtn = document.querySelector('#levelupSettingsBtn');
    out.levelBtn = { visible: !!lvBtn && lvBtn.getClientRects().length > 0, state: D.raw.state };
    if (lvBtn) lvBtn.click(); await sleep(60);
    out.levelModal = document.querySelector('#modal').classList.contains('active');
    if (out.levelModal) document.querySelector('#closeModal').click();
    return out;
  });
  check('战斗中齿轮先暂停再打开设置', gearEntry.byBtn.state === 'paused' && gearEntry.byBtn.modal, gearEntry.byBtn);
  check('商店右上角可以点设置', gearEntry.shopBtn.state === 'shop' && gearEntry.shopBtn.visible && gearEntry.shopModal, gearEntry.shopBtn);
  check('升级界面右上角可以点设置', gearEntry.levelBtn.state === 'levelup' && gearEntry.levelBtn.visible && gearEntry.levelModal, gearEntry.levelBtn);

  const lockToast = await page.evaluate(async () => {
    const D = __STARFALL__, sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    const box = document.getElementById('toast');
    box.innerHTML = '';
    while (D.raw.state === 'levelup') { D.choose(0); await sleep(10); if (D.gainOpen()) D.gainClose(); await sleep(10); }
    if (D.raw.state !== 'shop') { D.skipWave(); await sleep(300); }
    while (D.raw.state === 'levelup') { D.choose(0); await sleep(10); if (D.gainOpen()) D.gainClose(); await sleep(10); }
    box.innerHTML = '';
    const idx = D.raw.shop.offers.findIndex((o) => o && !o.sold);
    const name = D.raw.shop.offers[idx].ref.name;
    document.querySelector(`[data-lock="${idx}"]`).click(); await sleep(30);
    const a = { n: box.children.length, text: box.lastElementChild.textContent };
    document.querySelector(`[data-lock="${idx}"]`).click(); await sleep(30);
    const b = { n: box.children.length, text: box.lastElementChild.textContent };
    return { name, a, b, locked: D.raw.shop.offers[idx].locked };
  });
  check('锁定弹出“已锁定商品”提示', /已锁定商品/.test(lockToast.a.text) && lockToast.a.text.includes(lockToast.name), lockToast.a);
  check('再次点击弹“已解锁～”并与上一条堆叠', lockToast.b.text === '已解锁～' && lockToast.b.n === lockToast.a.n + 1 && lockToast.locked === false, lockToast.b);


  // ---------- 1.3.0 深色默认主题 + 设置里切换深浅 ----------
  await page.bringToFront();
  const themeInfo = await page.evaluate(() => ({
    theme: document.documentElement.dataset.theme,
    bodyBg: getComputedStyle(document.body).backgroundColor,
    text: getComputedStyle(document.querySelector('#menu .subtitle')).color,
    lg: document.documentElement.dataset.lg,
  }));
  check('默认深色：近黑底 + 浅色字', themeInfo.theme === 'dark' && themeInfo.bodyBg === 'rgb(5, 6, 10)' && /rgba\(228, 237, 250, 0\.74\)/.test(themeInfo.text), themeInfo);

  const themeSwitch = await page.evaluate(async () => {
    const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    document.querySelector('#settingsBtn').click(); await sleep(120);
    const pick = document.querySelector('#themePick');
    const lightOpt = pick && pick.querySelector('.tpopt[data-v="light"]');
    if (lightOpt) lightOpt.click();
    await sleep(700);
    const light = {
      theme: document.documentElement.dataset.theme,
      bodyBg: getComputedStyle(document.body).backgroundColor,
      ink: getComputedStyle(document.querySelector('#modal .panel')).color,
      shells: document.querySelectorAll('.lg-glass-shell').length,
      stored: localStorage.getItem('starfall.theme'),
    };
    document.querySelector('#themePick .tpopt[data-v="dark"]').click(); await sleep(700);
    const dark = { theme: document.documentElement.dataset.theme, bodyBg: getComputedStyle(document.body).backgroundColor };
    document.querySelector('#closeModal').click(); await sleep(100);
    return { light, dark, hasPick: !!pick };
  });
  check('设置里有主题滑块且可切到浅色', themeSwitch.hasPick && themeSwitch.light.theme === 'light' && themeSwitch.light.bodyBg !== 'rgb(5, 6, 10)' && themeSwitch.light.stored === 'light', themeSwitch.light);
  check('浅色下玻璃重新挂载', themeSwitch.light.shells > 0, themeSwitch.light);
  check('可切回深色', themeSwitch.dark.theme === 'dark' && themeSwitch.dark.bodyBg === 'rgb(5, 6, 10)', themeSwitch.dark);

  const layoutInfo = await page.evaluate(async () => {
    const D = __STARFALL__, sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    D.start('voyager', 'normal'); D.god(true); D.xp(9999); await sleep(280);
    const r = (el) => el.getBoundingClientRect();
    const panel = r(document.querySelector('#levelup .panel'));
    const stat = r(document.querySelector('#levelup .lvstats'));
    const pause = r(document.querySelector('#pauseBtn')), speed = r(document.querySelector('#speedBtn'));
    const skipShop = r(document.querySelector('#skipShopBtn')), skipLv = r(document.querySelector('#skipLvBtn'));
    return {
      state: D.raw.state,
      panelCx: Math.round(panel.left + panel.width / 2), vw: innerWidth,
      statRight: Math.round(stat.right), panelLeft: Math.round(panel.left), statW: Math.round(stat.width),
      gearTop: Math.round(pause.top), speedTop: Math.round(speed.top),
      skipShopTop: Math.round(skipShop.top), skipLvTop: Math.round(skipLv.top),
      skipLvText: document.querySelector('#skipLvBtn').textContent,
    };
  });
  check('升级页版式回到居中且属性面板在左侧不遮挡', layoutInfo.state === 'levelup' && Math.abs(layoutInfo.panelCx - layoutInfo.vw / 2) <= 3 && layoutInfo.statRight <= layoutInfo.panelLeft && layoutInfo.statW <= 200, layoutInfo);
  check('右侧按钮从上到下：设置、倍速、跳过商店、跳过升级', layoutInfo.gearTop < layoutInfo.speedTop && layoutInfo.speedTop < layoutInfo.skipShopTop && layoutInfo.skipShopTop < layoutInfo.skipLvTop, layoutInfo);
  check('跳过升级按钮带未选次数', /跳过升级\(\d+\)/.test(layoutInfo.skipLvText), layoutInfo.skipLvText);

  const statStyle = await page.evaluate(async () => {
    const D = __STARFALL__, sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    while (D.raw.state === 'levelup') { D.choose(0); await sleep(20); if (D.gainOpen()) D.gainClose(); await sleep(20); }
    if (D.raw.state !== 'shop') { D.skipWave(); await sleep(400); while (D.raw.state === 'levelup') { D.choose(0); await sleep(20); if (D.gainOpen()) D.gainClose(); } }
    const row = document.querySelector('#shop .statpanel .statrow');
    const span = row.querySelector('span'), b = row.querySelector('b');
    return { border: getComputedStyle(row).borderBottomColor, spanW: span.getBoundingClientRect().width, rowW: row.getBoundingClientRect().width, gap: Math.round(b.getBoundingClientRect().left - span.getBoundingClientRect().right) };
  });
  check('属性行分隔线加深', /rgba\(255, 255, 255, 0\.1\d?\)/.test(statStyle.border), statStyle.border);
  check('属性名与数值更靠近', statStyle.spanW / statStyle.rowW <= 0.52 && statStyle.gap <= 12, statStyle);

  const shopBehavior = await page.evaluate(async () => {
    const D = __STARFALL__, sleep = (ms) => new Promise((r) => setTimeout(r, ms)), box = document.getElementById('toast');
    box.innerHTML = '';
    D.raw.p.coins = 0; D.reroll(); await sleep(80); box.innerHTML = '';
    const idx = D.raw.shop.offers.findIndex((o) => o && !o.sold);
    document.querySelector('#shopGrid .shopitem[data-slot="' + idx + '"]').click(); await sleep(60);
    const afterCard = box.children.length;
    document.querySelector('[data-buy="' + idx + '"]').click(); await sleep(60);
    const afterBuy = box.children.length;
    const delays = [...document.querySelectorAll('#shopGrid .shopitem')].map((e) => getComputedStyle(e).animationDelay);
    const card = document.querySelector('#shopGrid .shopitem');
    return { afterCard, afterBuy, delays, sm: getComputedStyle(card, '::before').backgroundImage };
  });
  check('点商品空白不再弹余额不足', shopBehavior.afterCard === 0, shopBehavior.afterCard);
  check('点购买才弹余额不足', shopBehavior.afterBuy === 1, shopBehavior.afterBuy);
  check('商品卡同时出现（无逐个延迟）', shopBehavior.delays.every((d) => parseFloat(d) === 0 || d === '0s'), shopBehavior.delays);
  check('鼠标跟随白光已删除', shopBehavior.sm === 'none', shopBehavior.sm.slice(0, 60));

  const skipInfo = await page.evaluate(async () => {
    const D = __STARFALL__, sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    D.start('voyager', 'normal'); D.god(true); await sleep(120);
    document.querySelector('#skipLvBtn').click(); await sleep(60);
    D.xp(9999); await sleep(260);
    const label = document.querySelector('#skipLvBtn').textContent;
    const stateWithSkip = D.raw.state, pend = D.raw.p.pendingLevels, w0 = D.raw.run.wave;
    document.querySelector('#skipShopBtn').click();
    const t0 = performance.now();
    while (D.raw.run.wave === w0 && performance.now() - t0 < 2500) await sleep(16);
    return { label, stateWithSkip, pend, w0, w1: D.raw.run.wave, state: D.raw.state, waited: Math.round(performance.now() - t0) };
  });
  check('跳过升级：不弹升级页且保留次数', skipInfo.stateWithSkip === 'playing' && skipInfo.pend > 0 && /跳过升级\(\d+\)/.test(skipInfo.label), skipInfo);
  check('跳过商店：本波直接进下一波', skipInfo.w1 === skipInfo.w0 + 1 && skipInfo.state === 'playing', skipInfo);

  const instant = await page.evaluate(async () => {
    const D = __STARFALL__, sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    D.raw.run.skipLevelUp = false; D.start('voyager', 'normal'); D.god(true); D.xp(9999); await sleep(240);
    const beforeRows = [...document.querySelectorAll('#levelup .lvstats .statrow')].map((r) => r.textContent).join('|');
    D.choose(0); await sleep(80);
    const afterRows = [...document.querySelectorAll('#levelup .lvstats .statrow')].map((r) => r.textContent).join('|');
    return { changed: beforeRows !== afterRows, beforeLen: beforeRows.length, state: D.raw.state };
  });
  check('选完升级属性立即刷新', instant.changed && instant.beforeLen > 0, instant);

  // ---------- 密集波压力 ----------
  await page.bringToFront();
  await page.evaluate(() => { const D = __STARFALL__; D.start('engineer', 'hard'); D.god(true); D.gotoWave(18); });
  await sleep(1000);
  await page.evaluate(() => { const G = __STARFALL__.raw, e = G.enemies[0]; if (e) { for (let i = 0; i < 220; i++) G.enemies.push({ ...e, x: 30 + Math.random() * 1540, y: 30 + Math.random() * 840, hp: e.maxHp, dead: false }); } });
  await sleep(3500);
  const stress = await page.evaluate(() => __STARFALL__.snapshot());
  check('密集波次仍然流畅', stress.state === 'playing' && stress.enemies <= 260 && stress.bullets <= 700, stress);
  check('浏览器无运行时报错', errors.length === 0, errors);
} finally {
  await browser.close();
  await server.close();
}

const failed = results.filter((r) => !r.ok);
const summary = { driver: undefined, passed: results.length - failed.length, failed: failed.length, errors, failedTests: failed };
const reportPath = path.join(ART, 'test-report.json');
fs.writeFileSync(reportPath, JSON.stringify({ ...summary, results }, null, 2));
console.log(JSON.stringify({ passed: summary.passed, failed: summary.failed, errors, failedTests: failed }, null, 2));
console.log('报告：' + reportPath);
process.exit(failed.length ? 1 : 0);


