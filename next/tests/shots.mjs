// 迁移版三张图：菜单 / 战斗 / 商店（915×412 @2x）
import { chromium } from 'playwright'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
const here = path.dirname(fileURLToPath(import.meta.url))
const url = 'file://' + path.resolve(here, '../dist/index.html') + '?debug&seed=99'
const browser = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] })
const page = await browser.newPage({ viewport: { width: 915, height: 412 }, deviceScaleFactor: 2 })
const errs = []
page.on('pageerror', e => errs.push(String(e)))
await page.goto(url)
await page.waitForTimeout(1500)
await page.screenshot({ path: path.resolve(here, '../docs/spike/next-1-menu.png') })
await page.evaluate(() => { const A = window.__STARFALL__; A.start(); A.god(); for (let i = 0; i < 260; i++) A.step(); A.paints && A.paints() })
await page.waitForTimeout(800)
await page.screenshot({ path: path.resolve(here, '../docs/spike/next-2-battle.png') })
await page.evaluate(() => { const A = window.__STARFALL__; A.coins(99999); A.skipWave(); A.reroll() })
await page.waitForTimeout(900)
await page.screenshot({ path: path.resolve(here, '../docs/spike/next-3-shop.png') })
await browser.close()
console.log('errors', errs)
