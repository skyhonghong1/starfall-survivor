// 玻璃背后内容在运动时是否会重绘（live=false / live=true）
import { chromium } from 'playwright'
import { PNG } from 'pngjs'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
const here = path.dirname(fileURLToPath(import.meta.url))
const dist = path.resolve(here, '../dist/index.html')
const outDir = path.resolve(here, '../docs/spike')
const browser = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] })
const page = await browser.newPage({ viewport: { width: 1200, height: 700 }, deviceScaleFactor: 1 })
await page.goto('file://' + dist + '?anim=1')
await page.waitForTimeout(2500)
const boxes = []
for (let i = 0; i < 5; i++) { const b = await page.locator('[data-spike-hide]').nth(i).boundingBox().catch(() => null); if (b) boxes.push(b) }
console.error('boxes', JSON.stringify(boxes.map(b => [b.x, b.y])))
const still = boxes.find(b => b.y > 300) === undefined ? boxes[0] : boxes[0]
const live = boxes.filter(b => b.y > 300)[0]
await page.waitForTimeout(800)
const s1 = path.join(outDir, 'spike-live-1.png'); await page.screenshot({ path: s1 })
await page.waitForTimeout(700)
const s2 = path.join(outDir, 'spike-live-2.png'); await page.screenshot({ path: s2 })
await browser.close()
// 注意：?anim 时 live 卡片是第 3 个元素，这里按 y 位置重新取
const A = PNG.sync.read(fs.readFileSync(s1)), B = PNG.sync.read(fs.readFileSync(s2))
const inner = (b, pad) => ({ x: Math.round(b.x + pad), y: Math.round(b.y + pad), w: Math.round(b.width - pad * 2), h: Math.round(b.height - pad * 2) })
function mean(a, b, r) {
  let s = 0, n = 0
  for (let y = r.y; y < r.y + r.h; y++) for (let x = r.x; x < r.x + r.w; x++) {
    const i = (y * a.width + x) * 4
    s += (Math.abs(a.data[i] - b.data[i]) + Math.abs(a.data[i + 1] - b.data[i + 1]) + Math.abs(a.data[i + 2] - b.data[i + 2])) / 3; n++
  }
  return +(s / n).toFixed(2)
}
const out = { liveFalse: mean(A, B, inner(still, 20)), liveTrue: mean(A, B, inner(live, 20)) }
fs.writeFileSync(path.join(outDir, 'spike-live.json'), JSON.stringify(out, null, 2))
console.log(JSON.stringify(out))
