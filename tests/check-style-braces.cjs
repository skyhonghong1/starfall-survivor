#!/usr/bin/env node
// 检查 index.html 内 <style> 块的花括号是否配平。
// 只做括号配平（不解析 CSS 语义），用于拦住“多一个 } 让后面媒体查询整段失效”这类问题。
// 用法：node tests/check-style-braces.cjs [文件路径]
const fs = require('node:fs');
const path = require('node:path');

const file = process.argv[2] || path.join(__dirname, '..', 'index.html');
const html = fs.readFileSync(file, 'utf8');

const open = html.indexOf('<style>');
const close = html.indexOf('</style>');
if (open < 0 || close < 0) {
  console.error('未找到 <style> 块');
  process.exit(1);
}

const css = html.slice(open + '<style>'.length, close);

// 去掉注释与字符串，避免里面的 { } 干扰计数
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
    while (i < css.length && css[i] !== quote) {
      if (css[i] === '\\') i++;
      i++;
    }
    continue;
  }
  stripped += c;
}

const lineStarts = [0];
for (let i = 0; i < css.length; i++) if (css[i] === '\n') lineStarts.push(i + 1);
const locate = (offset) => {
  const base = html.slice(0, open + '<style>'.length).split('\n').length - 1;
  const before = css.slice(0, offset).split('\n').length - 1;
  return base + before;
};

let depth = 0;
let firstBad = -1;
for (let i = 0; i < stripped.length; i++) {
  if (stripped[i] === '{') depth++;
  else if (stripped[i] === '}') {
    depth--;
    if (depth < 0 && firstBad < 0) firstBad = i;
  }
}

console.log(`<style> 字符数 ${css.length}，结束深度 ${depth}`);
if (depth !== 0 || firstBad >= 0) {
  if (firstBad >= 0) console.error(`第 ${locate(firstBad)} 行附近出现多余的 }`);
  if (depth > 0) console.error(`缺少 ${depth} 个 }`);
  process.exit(1);
}
console.log('花括号配平 OK');
