# 星屑幸存者 · next（React 19 + TypeScript + Tailwind v4 + Liquid Glass UI）

这是界面层迁移的目标工程。旧的单文件版本仍在仓库根目录 `index.html`（并在 `legacy/index.html`
留了一份原样副本）作为对照基准；**在等价性测试全部通过之前，根目录 `index.html` 仍是发布物。**

## 命令

```bash
cd next
npm ci
npm run build      # 产出 next/dist/index.html（单文件，无外链，可 file:// 直接打开）
```

`vite.config.ts` 里用 `vite-plugin-singlefile` 把所有 JS/CSS/字体/精灵图内联，`base: './'`，
`assetsInlineLimit` 调到无穷大，所以 `dist/` 只有一个 `index.html`，不请求任何网络资源。

## 当前进度

- 阶段 0（画布能否被玻璃折射）：**已完成，结论是能**。方法与数据见 `docs/glass-spike.md`，
  截图在 `docs/spike/`。顺带测出"玻璃背后是快照、背景运动需 `live`"这一约束。
- 阶段 1（工程骨架）：**已完成** —— Vite 8 + React 19.3 + TS + Tailwind 4 + 单文件构建；
  8 张精灵图已从 base64 拆成 `src/assets/sprites/*.webp`（由 `scripts/extract-sprites.mjs` 生成，
  构建时再内联）；`src/components/liquid-glass/` 是原样复制的官方组件（38 个文件）。
  Linux 侧没有 Android SDK 与本机浏览器，`file://` 打开 `dist/index.html` 的验证是用
  Playwright + Chromium（SwiftShader）完成的，不是真机。
- 阶段 2（引擎搬运）、阶段 3（背景）、阶段 4（界面改写）：**未开始**。见仓库根的迁移报告。

## 许可证

本项目 MIT。第三方组件与依赖的清单见 `THIRD_PARTY_NOTICES.md`；liquid-glass 的版权声明保留在
`src/components/liquid-glass/` 各文件头部。
