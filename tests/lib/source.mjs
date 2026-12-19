// 多文件工程的“源码全文”：源码级断言都在这个拼接串上跑，
// 顺序与 index.html 的加载顺序一致（不含 vendor，避免把官方 kit 算进游戏源码）。
import fs from "node:fs";
import path from "node:path";

const ROOT = path.resolve(path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, "$1")), "../..");

const FILES = ["index.html", "css/core.css", "css/lg.css", "css/theme.css", "js/game.js", "js/glass.js", "js/ui.js", "js/stagefx.js"];

export function readSource(root = ROOT) {
  return FILES.map((f) => {
    const p = path.join(root, f);
    return fs.existsSync(p) ? fs.readFileSync(p, "utf8") : "";
  }).join("\n");
}

export function sourceSize(root = ROOT) {
  return FILES.reduce((n, f) => {
    const p = path.join(root, f);
    return n + (fs.existsSync(p) ? fs.statSync(p).size : 0);
  }, 0);
}

export const SOURCE_FILES = FILES;
