# 第三方组件与素材

本仓库代码以 MIT 许可证发布（见根目录 `LICENSE`）。随应用分发的第三方内容如下。

## 运行时依赖

| 组件 | 版本 | 许可证 | 用途 |
|---|---|---|---|
| Kotlin 标准库 (`org.jetbrains.kotlin:kotlin-stdlib`) | 2.0.21 | Apache License 2.0 | 运行时 |
| AndroidX Core (`androidx.core:core-ktx`) | 1.13.1 | Apache License 2.0 | 仅用 `PathParser` 解析武器图标 SVG 路径 |
| Android SDK / API | compileSdk 35, minSdk 26 | Android SDK License | 平台 API |

## 测试依赖（不随 APK 分发）

| 组件 | 版本 | 许可证 |
|---|---|---|
| JUnit 4 | 4.13.2 | Eclipse Public License 1.0 |
| Gradle | 8.9 | Apache License 2.0 |
| Android Gradle Plugin | 8.7.3 | Apache License 2.0 |

## 内置字体

- **Noto Sans CJK SC**（Regular / Bold），子集化为本游戏用到的 643 个字符（含 ASCII 与常用标点），文件位于 `app/src/main/assets/fonts/`。
- 版权：© 2014-2021 Adobe (http://www.adobe.com/)；来源：<https://github.com/googlefonts/noto-cjk>。
- 许可证：SIL Open Font License, Version 1.1。完整许可证文本随字体一起打包在 APK 中：`app/src/main/assets/fonts/OFL.txt`。
- 子集由 `tools/subset_font.py` 生成，未修改字形，只删除了未使用的字形。

## 美术素材

- `app/src/main/assets/sprites/*.webp`（8 张精灵图：`player`、`chaser`、`swarm`、`shooter`、`special`、`tank`、`boss1`、`boss2`）沿用本项目 v1.4.0 仓库内的原始素材，未重画，随仓库以 MIT 许可证分发。
- 武器 / 界面图标为 `Data.kt` 内的 SVG 路径（来自本项目设计稿），由 `PathParser` 在运行时描边绘制。
- 应用启动图标为 `res/drawable/ic_launcher_fg.xml` 矢量图，原创。

## 音效与音乐

- 全部音效与音乐由 `audio/AudioEngine.kt` 在运行时程序化合成（方波 / 正弦 / 三角 / 锯齿波 + 五声音阶旋律规则），不包含任何第三方音频文件或采样。
