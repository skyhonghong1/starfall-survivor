// 阶段 0：判断 liquid-glass 是否折射 <canvas> 内容
// 玻璃可见 vs 玻璃隐藏（同区域只剩 canvas 原图），比较边缘带与中心区像素差
import { chromium } from 'playwright'
import { PNG } from 'pngjs'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const dist = path.resolve(here, '../dist/index.html')
const outDir = path.resolve(here, '../docs/spike')
fs.mkdirSync(outDir, { recursive: true })

function diffStats(a, b, r) {
  let sum = 0, n = 0, max = 0
  for (let y = r.y; y < r.y + r.h; y++) {
    for (let x = r.x; x < r.x + r.w; x++) {
      const i = (y * a.width + x) * 4
      const d = (Math.abs(a.data[i] - b.data[i]) + Math.abs(a.data[i + 1] - b.data[i + 1]) + Math.abs(a.data[i + 2] - b.data[i + 2])) / 3
      sum += d; n++
      if (d > max) max = d
    }
  }
  return { mean: +(sum / n).toFixed(2), max: +max.toFixed(1) }
}

const browser = await chromium.launch({
  args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist', '--disable-dev-shm-usage'],
})
const page = await browser.newPage({ viewport: { width: 1200, height: 700 }, deviceScaleFactor: 1 })
const errors = []
page.on('console', m => { if (m.type() === 'error') errors.push(m.text()) })
page.on('pageerror', e => errors.push(String(e)))
await page.goto('file://' + dist)
await page.waitForTimeout(3500)

const ready = await page.evaluate(() => ({
  ready: document.querySelectorAll('[data-glass-ready]').length,
  hosts: document.querySelectorAll('[data-glass-host]').length,
  webgl2: !!document.createElement('canvas').getContext('webgl2'),
}))
const cardA = await page.locator('[data-spike-hide]').nth(0).boundingBox()
const cardB = await page.locator('[data-spike-hide]').nth(1).boundingBox()
const btnC = await page.locator('[data-spike-hide]').nth(2).boundingBox()
const pill = await page.locator('[data-spike-hide]').nth(3).boundingBox()

const shotA = path.join(outDir, 'spike-glass-on.png')
const shotB = path.join(outDir, 'spike-glass-off.png')
await page.screenshot({ path: shotA })
await page.evaluate(() => document.querySelectorAll('[data-spike-hide]').forEach(e => (e.style.visibility = 'hidden')))
await page.waitForTimeout(400)
await page.screenshot({ path: shotB })
await browser.close()

const A = PNG.sync.read(fs.readFileSync(shotA))
const B = PNG.sync.read(fs.readFileSync(shotB))
const rect = b => ({ x: Math.round(b.x), y: Math.round(b.y), w: Math.round(b.width), h: Math.round(b.height) })
const band = (b, w) => ({ x: b.x + 3, y: b.y + 20, w, h: b.h - 40 })
const core = b => ({ x: b.x + Math.round(b.w * 0.4), y: b.y + Math.round(b.h * 0.4), w: Math.round(b.w * 0.2), h: Math.round(b.h * 0.2) })
const rA = rect(cardA), rB = rect(cardB), rC = rect(btnC), rD = rect(pill)

const result = {
  webgl2: ready.webgl2, glassReady: ready.ready, glassHosts: ready.hosts, consoleErrors: errors,
  glassCard: { edge8px: diffStats(A, B, band(rA, 8)), edge1px: diffStats(A, B, band(rA, 1)), core: diffStats(A, B, core(rA)), whole: diffStats(A, B, rA) },
  frostedCSS: { edge8px: diffStats(A, B, band(rB, 8)), core: diffStats(A, B, core(rB)), whole: diffStats(A, B, rB) },
  glassPill: { edge8px: diffStats(A, B, band(rD, 8)), core: diffStats(A, B, core(rD)), whole: diffStats(A, B, rD) },
  glassButton: { edge8px: diffStats(A, B, band(rC, 8)), core: diffStats(A, B, core(rC)), whole: diffStats(A, B, rC) },
}
fs.writeFileSync(path.join(outDir, 'spike-result.json'), JSON.stringify(result, null, 2))
console.log(JSON.stringify(result, null, 2))
