# 星屑幸存者（Android 原生版 2.0.1）

横屏竞技场 Roguelite：走位、自动射击、收集星屑、在补给站构筑，撑过 20 波后进入无尽模式。离线运行，无账号、无内购、无广告，只申请震动权限。

![战斗](docs/screenshots/battle.png)

> `docs/screenshots/` 里的图是**桌面渲染预览**：用真实的界面绘制代码配一个 `android.graphics` 的 AWT 替身画出来的，**不是 Android 设备或模拟器截图**。字形、抗锯齿和真机会有差异。

| 选角 | 补给站 | 升级 |
|---|---|---|
| ![](docs/screenshots/select.png) | ![](docs/screenshots/shop.png) | ![](docs/screenshots/upgrade.png) |

## 下载与安装

在仓库 Releases 页下载 `starfall-survivor-2.0.1.apk`（发布后才会出现），在 Android 8.0（API 26）及以上设备上打开安装。首次安装需允许“安装未知应用”。旧版网页壳的最佳记录与设置不会迁移。

## 构建

需要 JDK 17、Android SDK Platform 35、Build-Tools 35.0.0。依赖版本：Gradle 8.14.9（wrapper）、Android Gradle Plugin 8.7.3、JUnit 4.13.2。

```bash
export ANDROID_HOME=/path/to/android-sdk   # 或在 local.properties 写 sdk.dir
./gradlew :core:test                       # 单元测试
./gradlew :app:assembleDebug               # 调试包
./gradlew :app:assembleRelease             # 无签名配置时产出未签名包
```

签名：在仓库根目录放 `keystore.properties`（已被 `.gitignore` 忽略）：

```properties
storeFile=/absolute/path/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

没有 Android SDK 时，可只跑核心单测：`JUNIT_JAR=... HAMCREST_JAR=... bash tools/run-core-tests.sh`。

改了界面文字后要重建字体子集：`python3 tools/build_fonts.py`（需要 fontTools 与系统 Noto Sans CJK）。

## 操作

- 左半屏按住拖动移动；武器自动索敌。设置里可改为固定摇杆并拖动摆放。
- 右下“跳过升级”是开关，待选次数会保留；“跳过商店”同样是开关，打完本波后直接进下一波。左侧按钮切换 1×/2×/3× 倍速。
- 返回键：关弹窗 → 暂停/继续 → 商店、升级时打开设置 → 回主菜单 → 退出。

## 规则摘要

- 20 波；每 5 波一个小 Boss，第 10 波星骸督军，第 20 波虚空母体。Boss 波必须击杀 Boss。
- 星屑既是货币也是经验。升级三选一；波间补给站可购买、锁定、刷新、合成、回收。
- 6 名英雄、3 档难度、12 把武器（Ⅰ–Ⅳ 阶）、42 件道具、23 种强化。完整规则见 `docs/GAME_SPEC.md`。

## 目录

- `core/` 纯 Java 规则层与单测；`app/` Android 界面、触控、音频
- `assets/` 精灵图与字体子集；`design/` UI 规范与原型；`docs/` 规则与验收

## 已知限制

- 尚未在任何 Android 设备或模拟器上运行过，见 `BUILD_REPORT.md`。
- 图标按钮没有无障碍名称，读屏软件无法使用。
- 道具与强化图标按效果类别复用。

## 许可

代码 MIT（`LICENSE`）；第三方内容见 `THIRD_PARTY.md`。
