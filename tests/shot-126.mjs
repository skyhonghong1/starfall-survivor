import fs from "node:fs";
import { launch } from "./lib/browser.mjs";
import { startServer } from "./lib/server.mjs";

const OUT = "tests/.artifacts";
fs.mkdirSync(OUT, { recursive: true });
const server = await startServer();
const browser = await launch();
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const shot = async (page, name) => {
  const buf = await page.screenshot();
  fs.writeFileSync(`${OUT}/${name}.png`, buf);
  console.log("shot", name, buf.length);
};

const page = await browser.newPage({ width: 1280, height: 720 });
await page.goto(`${server.url}/?debug=1&seed=123`);
await sleep(400);
await shot(page, "126-menu");

await page.evaluate(() => __STARFALL__.start());
await sleep(1000);
await shot(page, "126-battle");

const geo = await page.evaluate(() => {
  const b = (s) => { const el = document.querySelector(s); if (!el) return null; const r = el.getBoundingClientRect(); return [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)]; };
  return {
    lv: b("#hud .lvbadge"), hp: b("#hud .hpbar"), xp: b("#hud .xpbar"), chips: b("#hud .hudchips"),
    chipList: [...document.querySelectorAll("#hud .hudchips .chip")].map((c) => { const r = c.getBoundingClientRect(); return [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)]; }),
    gear: b("#pauseBtn"), clock: b("#hud .clock"), state: __STARFALL__.snapshot().state,
  };
});
console.log(JSON.stringify(geo));

await page.evaluate(() => { __STARFALL__.coins(80); __STARFALL__.skipWave(); });
await sleep(1400);
await shot(page, "126-shop");
console.log("state after skip", await page.evaluate(() => __STARFALL__.snapshot().state));

await page.evaluate(() => { const D = __STARFALL__; D.next(); });
await sleep(900);
await page.evaluate(() => { __STARFALL__.mods({ crit: .4, dodge: .2 }); __STARFALL__.xp(9999); });
await sleep(500);
await shot(page, "126-levelup");

await page.evaluate(() => __STARFALL__.choose(0));
await sleep(450);
await shot(page, "126-gain");

await page.evaluate(() => { const D = __STARFALL__; if (D.gainOpen()) D.gainClose(); D.pause(); });
await sleep(500);
await shot(page, "126-pause");

const page2 = await browser.newPage({ width: 915, height: 412, mobile: true, touch: true });
await page2.goto(`${server.url}/?debug=1&seed=7`);
await sleep(350);
await page2.evaluate(() => __STARFALL__.start());
await sleep(900);
await shot(page2, "126-battle-sm");
await page2.evaluate(() => { __STARFALL__.coins(60); __STARFALL__.skipWave(); });
await sleep(1500);
await shot(page2, "126-shop-sm");

await browser.close();
await server.close();
