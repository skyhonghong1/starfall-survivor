// 阶段 2：引擎等价性——legacy 单文件与迁移版执行同一串调试指令，逐检查点比较 snapshot()
import { chromium } from 'playwright'
import path from 'node:path'
import fs from 'node:fs'
import { fileURLToPath } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const root = path.resolve(here, '../..')
const targets = {
  legacy: 'file://' + path.join(root, 'legacy/index.html') + '?debug&seed=1234',
  next: 'file://' + path.join(here, '../dist/index.html') + '?debug&seed=1234',
}

// 关掉 rAF：让 step() 成为唯一的时间来源，两台机器才会逐帧一致
const STEPS = [
  ['start', [], 'start'],
  ['step', 90, 'step90'],
  ['killAll', [], 'killAll'],
  ['step', 90, 'step90b'],
  ['gotoWave', 5, 'wave5'],
  ['step', 120, 'wave5+120'],
  ['hurt', 7, 'hurt7'],
  ['coins', 9999, 'coins'],
  ['step', 60, 'step60'],
  ['snapshot', [], 'snapA'],
  ['choose', 0, 'choose0'],
  ['step', 30, 'afterChoose'],
  ['snapshot', [], 'snapB'],
  ['skipWave', [], 'skipToShop'],
  ['coins', 99999, 'rich'],
  ['buy', 0, 'buy0'],
  ['reroll', [], 'reroll'],
  ['buy', 1, 'buy1'],
  ['merge', 0, 'merge0'],
  ['recycle', 0, 'recycle0'],
  ['step', 30, 'afterShopOps'],
  ['snapshot', [], 'snapC'],
  ['next', [], 'nextWave'],
  ['step', 120, 'wave2'],
  ['snapshot', [], 'snapD'],
  ['spawnBoss', 1, 'boss1'],
  ['step', 60, 'boss60'],
  ['snapshot', [], 'snapE'],
]

async function run(url) {
  const browser = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] })
  const page = await browser.newPage({ viewport: { width: 915, height: 412 } })
  const errors = []
  page.on('pageerror', e => errors.push(String(e)))
  // 主循环停摆：所有推进只来自 step()
  await page.addInitScript(() => { window.requestAnimationFrame = () => 0 })
  await page.goto(url)
  await page.waitForTimeout(1200)
  const out = []
  for (const [fn, args, label] of STEPS) {
    const r = await page.evaluate(([fn, args]) => {
      const A = window.__STARFALL__
      try {
        if (fn === 'step') { for (let i = 0; i < args; i++) A.step() }
        else if (args === null || args === undefined) A[fn]()
        else A[fn](args)
      } catch (e) { return { err: String(e) } }
      return { snap: A.snapshot() }
    }, [fn, args])
    out.push({ label, ...r })
  }
  await browser.close()
  return { out, errors }
}

const a = await run(targets.legacy)
const b = await run(targets.next)
const diffs = []
for (let i = 0; i < a.out.length; i++) {
  const x = JSON.stringify(a.out[i]), y = JSON.stringify(b.out[i])
  if (x !== y) diffs.push({ label: a.out[i].label, legacy: a.out[i], next: b.out[i] })
}
const report = { checkpoints: a.out.length, diffs: diffs.length, errors: { legacy: a.errors, next: b.errors }, detail: diffs.slice(0, 3) }
fs.writeFileSync(path.resolve(here, '../docs/spike/equivalence.json'), JSON.stringify({ report, legacy: a.out, next: b.out }, null, 1))
console.log(JSON.stringify(report, null, 1))
