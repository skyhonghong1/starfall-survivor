#!/usr/bin/env node
// 检查每个 CSS 文件的花括号是否配平（不解析语义）。
// 多文件工程：默认扫 css/*.css；也可以传具体文件。
// 用法：node tests/check-style-braces.cjs [文件…]
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const files = process.argv.slice(2).length
  ? process.argv.slice(2)
  : fs.readdirSync(path.join(root, 'css')).filter((f) => f.endsWith('.css')).map((f) => path.join(root, 'css', f));

let bad = 0;
for (const file of files) {
  const css = fs.readFileSync(file, 'utf8');
  let stripped = '';
  for (let i = 0; i < css.length; i++) {
    const c = css[i];
    if (c === '/' && css[i + 1] === '*') {
      const end = css.indexOf('*/', i + 2);
      i = end < 0 ? css.length : end + 1;
      continue;
    }
    if (c === '"' || c === "'") {
      const quote = c;
      i++;
      while (i < css.length && css[i] !== quote) { if (css[i] === '\\') i++; i++; }
      continue;
    }
    stripped += c;
  }
  let depth = 0, firstBad = -1;
  for (let i = 0; i < stripped.length; i++) {
    if (stripped[i] === '{') depth++;
    else if (stripped[i] === '}') { depth--; if (depth < 0 && firstBad < 0) firstBad = i; }
  }
  const name = path.basename(file);
  if (depth !== 0 || firstBad >= 0) {
    bad++;
    if (firstBad >= 0) console.error(`${name}: 第 ${css.slice(0, firstBad).split('\n').length} 行有多余的 }`);
    if (depth > 0) console.error(`${name}: 缺少 ${depth} 个 }`);
  } else {
    console.log(`${name}: ${css.length} 字符，配平 OK`);
  }
}
process.exit(bad ? 1 : 0);
