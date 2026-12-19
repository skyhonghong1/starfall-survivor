// 冒烟：单文件 dist/index.html 用 file:// 打开，引擎是否启动
import { chromium } from 'playwright'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
const here = path.dirname(fileURLToPath(import.meta.url))
const browser = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] })
const page = await browser.newPage({ viewport: { width: 915, height: 412 }, deviceScaleFactor: 2 })
const errors = []
page.on('console', m => { if (m.type() === 'error') errors.push(m.text()) })
page.on('pageerror', e => errors.push('pageerror: ' + String(e)))
await page.goto('file://' + path.resolve(here, '../dist/index.html') + '?debug&seed=7')
await page.waitForTimeout(2500)
const info = await page.evaluate(() => ({
  starfall: typeof window.__STARFALL__,
  screen: document.querySelector('.screen.active')?.id,
  ver: document.getElementById('verText')?.textContent,
  canvas: (() => { const c = document.getElementById('game'); return c ? [c.width, c.height] : null })(),
  apiKeys: Object.keys(window.__STARFALL__ || {}).slice(0, 12),
  requests: performance.getEntriesByType('resource').map(r => r.name).filter(n => !n.startsWith('data:')).length,
}))
await page.screenshot({ path: path.resolve(here, '../docs/spike/next-menu.png') })
await browser.close()
console.log(JSON.stringify({ ...info, errors }, null, 1))
