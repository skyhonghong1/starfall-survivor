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
await shot(page, "128-menu");

await page.evaluate(() => __STARFALL__.start());
await sleep(800);
await page.evaluate(() => { const D = __STARFALL__; D.coins(220); D.skipWave(); });
await sleep(1500);
await shot(page, "128-shop");

const label = await page.evaluate(() => {
  const b = document.querySelector("#rerollBtn");
  const p = b.querySelector(".price");
  return { text: b.textContent, cls: p && p.className, color: p && getComputedStyle(p).color, disabled: b.disabled };
});
console.log(JSON.stringify(label));

await page.evaluate(() => { const D = __STARFALL__; D.coins(2 - D.raw.p.coins); });
await sleep(200);
const poor = await page.evaluate(() => {
  const b = document.querySelector("#rerollBtn"), p = b.querySelector(".price");
  return { text: b.textContent, cls: p.className, color: getComputedStyle(p).color };
});
console.log(JSON.stringify(poor));

await page.evaluate(() => document.querySelector("#rerollBtn").click());
await sleep(260);
await shot(page, "128-shop-poor");

await page.evaluate(() => document.querySelector("#rerollBtn").click());
await sleep(120);
await page.evaluate(() => document.querySelector("#rerollBtn").click());
await sleep(300);
await shot(page, "128-toast-stack");

await browser.close();
await server.close();
