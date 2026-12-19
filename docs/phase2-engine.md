# 阶段 2：引擎搬运（进行中的第一个切片）

## 做了什么

`next/src/engine/game.ts` 是把 legacy 单文件里那段 IIFE（450 行、96KB 的游戏代码）**原样**包成
`export function bootGame(opts)`，唯一改动是把 `const SPRITE_SOURCES={...base64...}` 这一行换成
`const SPRITE_SOURCES = opts.sprites;`，精灵改由构建期导入的 `src/assets/sprites/*.webp` 提供
（8 张，196,450B，与原 base64 同一批字节）。文件头加了 `// @ts-nocheck`，因为这段代码本身没有类型。

`next/src/legacy/markup.ts` 是 `<body>` 里的静态结构（64 行）原样字符串，`next/src/App.tsx` 先用
`dangerouslySetInnerHTML` 挂上，再调用 `bootGame()`。`legacy.css` 是从单文件里抽出的三块样式
（基础样式、浅色主题、HUD/对比度修正），跳过的是 IIFE 玻璃专用的 `lg-kit-css` / `theme-fix-glass`
/ `theme-1212-liquid`。

**必须说清楚**：这一步只是让引擎在新构建里跑起来，**界面仍然完全是旧 DOM**，React 目前只做了
"挂载容器 + 启动引擎"两件事。阶段 4 的逐屏改写尚未开始。

## 为什么没按"拆成模块"

提示词要求把逻辑拆成 数据表/随机数/状态/更新/渲染/输入/音频/存档 七个模块。但这 450 行是一个
闭包，`G`、`p`、`enemies`、`W` 等几百个标识符在全部小节之间自由共享；拆模块必须把每一个引用改写
成 `state.xxx`，那不是"逐行搬运"，而是一次大规模重构，且一旦出错，等价性测试只能告诉你"错了"，
不能告诉你"错在哪一行"。本阶段的顺序是：先原样搬运 + 建立等价性证据，再在**同一份**等价性脚本
的保护下逐块抽出模块。

## 等价性证据

`next/tests/equivalence.mjs`：同一串调试指令分别打在 `legacy/index.html` 与 `next/dist/index.html`
上，逐检查点比较 `snapshot()` 的完整 JSON。

- 关键手法：`page.addInitScript(() => { window.requestAnimationFrame = () => 0 })`，
  让 `step()` 成为唯一的时间来源；否则两侧真实帧率不同，`time`/`enemies` 必然漂移
  （第一次不带这一步时，11 个检查点里有 8 个不一致，全部来自帧时序，不是逻辑）。
- 指令序列：start → step90 → killAll → step90 → gotoWave 5 → step120 → hurt 7 → coins 9999 →
  step60 → choose 0 → step30 → skipWave（进商店）→ coins 99999 → buy0 → reroll → buy1 → merge0 →
  recycle0 → step30 → next（下一波）→ step120 → spawnBoss 1 → step60。
- 结果：**27 个检查点、0 处差异**，两侧 `pageerror` 均为空。明细见 `next/docs/spike/equivalence.json`。

同屏目检：`next/docs/spike/cmp-legacy.png` 与 `cmp-next.png`（915×412 @2x，同一 seed 同一串指令），
战场、HUD、精灵、掉落物一致。

## 还没做

- 模块拆分（见上）、`src/engine` 之外的 React 界面层、HUD 80ms 直写 DOM 的重构
- 阶段 3 背景、阶段 4 十一个界面的液态玻璃改写、三视口截图、折射像素测试、性能预算、CI 切换
