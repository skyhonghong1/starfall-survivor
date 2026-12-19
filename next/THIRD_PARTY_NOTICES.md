# Third-party notices

本工程（`next/`）直接复制了开源项目 **Liquid Glass UI**（作者 bilalgursen）的组件与渲染引擎文件，
放在 `src/components/liquid-glass/`，**未做任何修改**。该目录下每个文件头部保留了原项目的版权与
MIT 声明；原项目许可证见仓库 `LICENSE`（本项目自身）与 `next/src/components/liquid-glass/` 内各文件头。

| 依赖 | 版本 | 许可证 | 用途 | 与本项目（MIT）兼容 |
| --- | --- | --- | --- | --- |
| liquid-glass（复制源码，非 npm 包） | 取自 `liquidglass.onemorethink.dev/r/liquid-glass.json`，2026-12-19 | MIT | 玻璃组件与 WebGL2 引擎 | 是 |
| @ui-sdk/core | 0.1.0-beta.13 | Apache-2.0 | 组件行为（键盘、焦点、表单、ARIA） | 是（Apache-2.0 → MIT 兼容） |
| @ui-sdk/react | 0.1.0-beta.13 | Apache-2.0 | 同上，React 绑定 | 是 |
| three | 0.187.0 | MIT | RangeSlider / Switch / Checkbox 的第二套 WebGL2 渲染器 | 是 |
| react / react-dom | 19.3.1 | MIT | 界面层 | 是 |
| class-variance-authority | 0.7.1 | Apache-2.0 | shadcn 脚手架生成的样式变体 | 是 |
| clsx / tailwind-merge | 2.1.1 / 3.x | MIT | `cn()` 工具 | 是 |
| lucide-react | 1.94.0 | ISC | shadcn 脚手架默认图标集（仅在用到时引入） | 是 |
| @fontsource-variable/geist | 5.3.1 | OFL-1.1 | 字体（shadcn 脚手架默认，未在界面中使用时可删） | 是（OFL 允许嵌入，保留声明即可） |
| tw-animate-css | 1.5.0 | MIT | Tailwind 动画工具类 | 是 |
| vite / vite-plugin-singlefile / tailwindcss | 8.4.4 / 2.3.4 / 4.3.5 | MIT | 构建 | 仅构建期，不进产物 |

`three` 已安装但当前阶段只由 `controls/`（RangeSlider、Switch、Checkbox）在运行时按需使用；
阶段 4 用到这三类控件时才会真正进入产物体积统计。

字体：`@fontsource-variable/geist` 由 shadcn 脚手架写入依赖，界面若不需要请删除，避免无谓体积。
