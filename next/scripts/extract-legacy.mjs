// 从 legacy 单文件里切出：<body> 静态标记、游戏脚本、基础样式
// 逐行搬运，不做任何改写；只为让 React 工程能跑起同一份引擎，作为等价性对照
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
const here = path.dirname(fileURLToPath(import.meta.url))
const src = path.resolve(here, '../../index.html')
const text = fs.readFileSync(src, 'utf8')
const lines = text.split('\n')

// 1) body 静态标记：<body> 之后到第一个 <script> 之前
const bodyStart = lines.findIndex(l => l.startsWith('<body'))
const scriptStart = lines.findIndex(l => l.trim() === '<script>')
const markup = lines.slice(bodyStart + 1, scriptStart).join('\n')
fs.mkdirSync(path.resolve(here, '../src/legacy'), { recursive: true })
fs.writeFileSync(path.resolve(here, '../src/legacy/markup.ts'),
  `// 由 scripts/extract-legacy.mjs 从 legacy/index.html 切出，原样保留\nconst markup = ${JSON.stringify(markup)}\nexport default markup\n`)

// 2) 游戏脚本：<script> 之后到对应 </script> 之前
const scriptEnd = lines.findIndex((l, i) => i > scriptStart && l.trim() === '</script>')
let code = lines.slice(scriptStart + 1, scriptEnd).join('\n')
// 精灵图改为构建期导入的真实 webp（内容与原先的 base64 相同），其余一字不改
code = code.split('\n').map(l => l.startsWith('const SPRITE_SOURCES=') ? 'const SPRITE_SOURCES = opts.sprites;' : l).join('\n')
fs.writeFileSync(path.resolve(here, '../src/engine/game.ts'),
  `// @ts-nocheck\n// 由 scripts/extract-legacy.mjs 从 legacy/index.html 原样切出的引擎（IIFE 全文未改一字）\n// 这是一次"搬运"，不是重写：任何行为差异都应视为 bug，用 tests/equivalence.mjs 对照\nexport function bootGame(opts) {\n${code}\n}\n`)
console.log('markup lines', scriptStart - bodyStart - 1, 'code lines', scriptEnd - scriptStart - 1)

// 3) 样式：保留基础样式与主题覆盖，跳过 IIFE 玻璃专用的三块
const styles = [...text.matchAll(/<style([^>]*)>([\s\S]*?)<\/style>/g)]
const skip = new Set(['lg-kit-css', 'theme-fix-glass', 'theme-1212-liquid'])
let css = ''
for (const m of styles) {
  const id = (m[1].match(/id="([^"]+)"/) || [, ''])[1]
  if (skip.has(id)) continue
  css += `\n/* ==== style${id ? ' #' + id : ''} ==== */\n${m[2]}\n`
}
fs.writeFileSync(path.resolve(here, '../src/legacy/legacy.css'), css)
console.log('css bytes', css.length, 'blocks', styles.length - skip.size)
