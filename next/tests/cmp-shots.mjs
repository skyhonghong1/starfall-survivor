// 同一串指令下 legacy 与迁移版各截一张，用于目检是否一致
import { chromium } from 'playwright'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
const here = path.dirname(fileURLToPath(import.meta.url))
const root = path.resolve(here, '../..')
const targets = { legacy: 'file://' + path.join(root, 'legacy/index.html'), next: 'file://' + path.join(here, '../dist/index.html') }
const browser = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] })
for (const [name, url] of Object.entries(targets)) {
  const page = await browser.newPage({ viewport: { width: 915, height: 412 }, deviceScaleFactor: 2 })
  await page.goto(url + '?debug&seed=99')
  await page.waitForTimeout(1500)
  const info = await page.evaluate(() => {
    const A = window.__STARFALL__
    A.start(); A.god()
    for (let i = 0; i < 260; i++) A.step()
    const s = A.state()
    return { state: A.snapshot().state, enemies: A.raw.enemies.length, active: document.querySelector('.screen.active')?.id, sprLoaded: Object.keys(A.raw.p || {}).length }
  })
  await page.waitForTimeout(1200)
  await page.screenshot({ path: path.resolve(here, `../docs/spike/cmp-${name}.png`) })
  console.log(name, JSON.stringify(info))
  await page.close()
}
await browser.close()
