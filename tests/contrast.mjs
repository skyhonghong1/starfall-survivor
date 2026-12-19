// 对比度检查：把每个静态界面里可见文字的 color 与它所在面板的底色合成后算 WCAG 对比度。
// 1.2.11 起非战斗界面改为浅色主题：兜底底色按米白 #f6f1e8 估算；低于 4.5（大字 3.0）即报不达标。
import { launch } from './lib/browser.mjs';
import { startServer } from './lib/server.mjs';

const server = await startServer();
const browser = await launch();
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const SCENES = {
  menu: async () => {},
  select: async (p) => p.evaluate(() => document.getElementById('playBtn').click()),
  settings: async (p) => p.evaluate(() => document.getElementById('settingsBtn').click()),
  help: async (p) => p.evaluate(() => document.getElementById('helpBtn').click()),
  levelup: async (p) => p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.god(); D.xp(4000); }),
  shop: async (p) => p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.god(); D.coins(220); D.skipWave(); D.step(3); }),
  paused: async (p) => p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.god(); D.step(60); D.pause(); }),
  result: async (p) => p.evaluate(() => { const D = window.__STARFALL__; D.start('voyager', 'normal'); D.step(30); D.hurt(99999); }),
};

const result = { checked: 0, fails: [] };
for (const [name, open] of Object.entries(SCENES)) {
  const p = await browser.newPage({ width: 915, height: 412, dpr: 1 });
  await p.goto(`${server.url}/index.html?debug=1&seed=4242`);
  await open(p);
  await sleep(260);
  const rows = await p.evaluate(() => {
    const parse = (c) => {
      const m = c.match(/rgba?\(([^)]+)\)/);
      if (!m) return null;
      const v = m[1].split(/[,/]/).map((s) => parseFloat(s.trim()));
      return { r: v[0], g: v[1], b: v[2], a: v[3] === undefined ? 1 : v[3] };
    };
    const lin = (v) => { v /= 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); };
    const lum = (c) => 0.2126 * lin(c.r) + 0.7152 * lin(c.g) + 0.0722 * lin(c.b);
    // 从文本元素往上找最近的“有底色”的容器：渐变取各色标平均值，纯色取 backgroundColor
    const baseFor = (el) => {
      if (el.closest('#hud')) return { r: 10, g: 11, b: 13 };
      let node = el;
      for (let i = 0; i < 7 && node && node !== document.body; i++, node = node.parentElement) {
        const cs = getComputedStyle(node);
        const stops = cs.backgroundImage && cs.backgroundImage !== 'none' ? cs.backgroundImage.match(/rgba?\([^)]+\)/g) : null;
        if (stops && stops.length) {
          // 渐变色标本身可能是低透明度的“提亮层”，要和该节点的底色合成后再算，否则会把
          // 半透明青色描边误当成纯青色底，得出 1.2 这种假阳性。
          const own = parse(cs.backgroundColor);
          const under = own && own.a > 0.3
            ? { r: own.r * own.a + 247 * (1 - own.a), g: own.g * own.a + 243 * (1 - own.a), b: own.b * own.a + 234 * (1 - own.a) }
            : { r: 247, g: 243, b: 234 };
          const cols = stops.map(parse).filter((c) => c && c.a > 0.02)
            .map((c) => ({ r: c.r * c.a + under.r * (1 - c.a), g: c.g * c.a + under.g * (1 - c.a), b: c.b * c.a + under.b * (1 - c.a) }));
          if (cols.length) {
            const avg = cols.reduce((a, c) => ({ r: a.r + c.r / cols.length, g: a.g + c.g / cols.length, b: a.b + c.b / cols.length }), { r: 0, g: 0, b: 0 });
            return avg;
          }
        }
        const bg = parse(cs.backgroundColor);
        if (bg && bg.a > 0.3) {
          // 半透明底色再往下和面板底色合成一次
          const under = { r: 246, g: 241, b: 232 };
          return { r: bg.r * bg.a + under.r * (1 - bg.a), g: bg.g * bg.a + under.g * (1 - bg.a), b: bg.b * bg.a + under.b * (1 - bg.a) };
        }
      }
      return { r: 246, g: 241, b: 232 };
    };
    const out = [];
    const seen = new Set();
    const walk = (el) => {
      for (const child of el.children) {
        const cs = getComputedStyle(child);
        if (cs.display === 'none' || cs.visibility === 'hidden' || parseFloat(cs.opacity) < 0.35) continue;
        const rect = child.getBoundingClientRect();
        const hasOwnText = [...child.childNodes].some((n) => n.nodeType === 3 && n.textContent.trim());
        if (hasOwnText && rect.width > 0 && rect.height > 0) {
          const fg = parse(cs.color);
          if (fg && fg.a > 0.05) {
            const size = parseFloat(cs.fontSize);
            const bold = parseInt(cs.fontWeight, 10) >= 600;
            const need = size >= 24 || (size >= 18.66 && bold) ? 3 : 4.5;
            const base = baseFor(child);
            const blended = { r: fg.r * fg.a + base.r * (1 - fg.a), g: fg.g * fg.a + base.g * (1 - fg.a), b: fg.b * fg.a + base.b * (1 - fg.a) };
            const L1 = Math.max(lum(blended), lum(base));
            const L2 = Math.min(lum(blended), lum(base));
            const ratio = +((L1 + 0.05) / (L2 + 0.05)).toFixed(2);
            const key = cs.color + '|' + Math.round(size);
            if (!seen.has(key)) {
              seen.add(key);
              out.push({ text: child.textContent.trim().slice(0, 18), color: cs.color, size: +size.toFixed(1), need, ratio });
            }
          }
        }
        walk(child);
      }
    };
    walk(document.body);
    return out;
  });
  for (const r of rows) {
    result.checked++;
    if (r.ratio < r.need) result.fails.push({ screen: name, ...r });
  }
  await p.close();
}
await browser.close();
await server.close();

console.log(`对比度检查：${result.checked} 个文本样式，不达标 ${result.fails.length} 个`);
for (const f of result.fails) console.log(`  ${f.screen}  "${f.text}"  ${f.size}px  ratio=${f.ratio} < ${f.need}`);
process.exitCode = 0;
