// 从 legacy 单文件里把 SPRITE_SOURCES 的 8 张 webp 拆成真实文件
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
const here = path.dirname(fileURLToPath(import.meta.url))
const legacy = fs.readFileSync(path.resolve(here, '../../index.html'), 'utf8')
const m = legacy.match(/const SPRITE_SOURCES\s*=\s*\{([\s\S]*?)\};/)
if (!m) throw new Error('SPRITE_SOURCES not found')
const body = m[1]
const outDir = path.resolve(here, '../src/assets/sprites')
fs.mkdirSync(outDir, { recursive: true })
const re = /"([a-zA-Z0-9_]+)"\s*:\s*"data:image\/([a-z]+);base64,([A-Za-z0-9+/=]+)"/g
let mm, count = 0, total = 0, imports = []
while ((mm = re.exec(body))) {
  const [, key, ext, b64] = mm
  const buf = Buffer.from(b64, 'base64')
  fs.writeFileSync(path.join(outDir, `${key}.${ext}`), buf)
  imports.push(`import ${key} from './sprites/${key}.${ext}'`)
  count++; total += buf.length
  console.log(key, ext, buf.length)
}
const ts = `// 由 scripts/extract-sprites.mjs 从 legacy/index.html 的 SPRITE_SOURCES 拆出；构建时由 Vite 内联回单文件
${imports.join('\n')}

export const SPRITE_SOURCES: Record<string, string> = { ${imports.map(i => { const k = i.split(' ')[1]; return `${k}` }).join(', ')} }
`
fs.writeFileSync(path.resolve(here, '../src/assets/sprites.ts'), ts)
console.log('files', count, 'bytes', total)
