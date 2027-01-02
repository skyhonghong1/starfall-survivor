# 构建与交付报告

## 2.0.1 修订（以本节为准，下文为 2.0.0 原始记录）

用户反馈 2.0.0 实机会闪退。**闪退原因没有定位**：未拿到日志；用随机多指点按、返回键、失焦和音频线程并发压测（30 组 × 5000 帧）未能复现。本版做了：

- 新增 `CrashLog`：记录 Java 异常栈；Android 11+ 另读取系统记录的原生崩溃、无响应、内存不足。下次启动弹窗显示，可复制。只存本机。
- 加固两处可能的问题（均未证实与闪退有关）：一次点击后到下一帧前丢弃旧热区；音频线程异常只静音。
- 跳过商店改为开关，本波打完后生效（替代 RULE_ISSUES 第 2 项的长按方案）。
- 新增 1×/2×/3× 倍速（改变 RULE_ISSUES 第 7 项结论）。
- versionName 2.0.1，versionCode 20001。

本版执行过：核心单测 49 通过；替身编译与桌面渲染通过；改动后压测 20 组无异常。CrashLog 和弹窗只过了替身编译。本版未在 Android 上构建或运行。若验证方改过 2.0.0 的源码才编译通过，需要把那些改动合并进来。

**结论先行：没有构建出 APK。** 交付环境没有 Android SDK，也无法下载依赖。app 模块只用手写的 Android API 替身编译过，从未经过真实 SDK、AAPT、Gradle 插件或设备。

## 1. 语言、工具与版本

Java 17（无 Kotlin、无 AndroidX）；模块 `:core`（纯 Java）与 `:app`。Gradle 8.14.9、AGP 8.7.3、compileSdk/targetSdk 35、minSdk 26、Build-Tools 35.0.0、JUnit 4.13.2、Hamcrest 1.3。

## 2. 实际执行过的

本机 JDK 21.0.13（用 `javac --release 17`，没有用真正的 JDK 17 运行）。

| 命令 / 动作 | 结果 |
|---|---|
| `bash tools/run-core-tests.sh` | `OK (48 tests)`，0 失败 |
| `python3 tools/build_fonts.py --check` | 两个字重缺字 0 |
| 核心与 app 全部源码 + Android 替身，`javac --release 17` | 编译通过 |
| 桌面渲染 18 个画面 | 成功，见 `docs/screenshots/` |
| 随机点按真实界面代码 + 自动走位（36 种子，一半无敌并削弱 Boss） | 74 局、108 万帧、25427 次点击，最高到第 39 波，无异常，无控件越界。此后只改过换屏淡入、玩家绘制宽度和字体子集 |
| `gradle wrapper --offline` | 生成 wrapper 成功 |
| CI YAML 语法解析 | 通过 |

替身和试玩脚本是临时验证工具，不在交付包里。替身签名按记忆编写，**不能证明与真实 Android API 一致**。

## 3. 未执行

- `./gradlew :core:test`、`:app:assembleDebug`、`:app:assembleRelease`、lint：无 Android SDK、无依赖源。
- APK、`aapt2`、`apksigner`、证书指纹：没有 APK，全部没有。
- GitHub Actions：只写了文件，能否通过未知。
- 任何真机或模拟器测试。

## 4. 未验证清单

触摸与多指、长按手感、摇杆与系统返回手势冲突、返回键、震动、声音与延迟、刘海与各屏幕比例、切后台与失焦暂停、竖屏提示、沉浸全屏、设置与记录持久化、帧率与内存、自适应图标、字体在真机的渲染。

## 5. 目录树

```
.github/workflows/android.yml   单测、构建、签名校验、打 tag 发 Release
app/                            Android 模块：界面、触控、音频、清单与图标
core/                           规则、数据表、合成器及单元测试
assets/sprites/                 8 张原版精灵图
assets/fonts/                   中文字体子集与 OFL 许可
design/                         UI 规范、tokens、原型、设计稿
docs/                           GAME_SPEC、RULE_ISSUES、ACCEPTANCE、screenshots
tools/                          无 SDK 单测脚本、字体子集脚本
gradle/ gradlew gradlew.bat     Gradle wrapper
build.gradle settings.gradle gradle.properties
README.md LICENSE THIRD_PARTY.md BUILD_REPORT.md
.gitignore .gitattributes
```

## 6. GAME_SPEC 18 节映射

见 `docs/ACCEPTANCE.md`。

## 7. RULE_ISSUES 13 项结果

1. Boss 波跳过商店直接过关：已修复，有单测。
2. 普通波长按即过关：按现规格，加 600ms 长按。
3. 经济只放大波次补给：按现规格。
4. 强化无传说档：回退全池。
5. 幸运算法：采用旧代码算法（数值取自设计包记载）。
6. 奇点弹芯：保持伤害 +20%。
7. 1x–4x 倍速：未做。
8. 属性面板做了，说明页未做。
9. “全屏横屏”按钮：已删，恒定横屏全屏。
10. 场地、半径等数值：取设计包“补充数值”。
11. 无尽直接进第 21 波。
12. 不迁移旧存档。
13. 精灵图沿用；来源待所有者确认。

## 8. UI 与原型对照

已实现：主菜单、选角、战斗 HUD、升级三选一、补给站、暂停、结算（胜/负）、设置、属性面板、武器操作、确认弹窗、摇杆放置、竖屏提示、提示条与飘字。以上在桌面渲染中看过，**均未做 Android 截图验证**，也没有逐像素比对设计稿。

## 9. 偏差与未完成

- 未给图标按钮提供无障碍名称（UI_SPEC 第 4 节要求）。
- 没有 Boss 登场动画，只有提示与音效（第 7 节）。
- 精灵没有旧版的深色描边；敌人染色取自原型并自行补齐其余种类。
- “场地铺满、控件叠加四角”的分支实际走不到（虚拟画布至少 844×390），4:3 屏上是场地居中、上下留白。
- 数字没有使用单独的拉丁字体，统一用 Noto。
- 升级页左侧属性按生存/输出/收益分页显示。
- 提示条位置：补给站放顶部，避免盖住底部按钮。
- 暂停时停音乐；中途退出本局不写最佳记录。
- 规格未给的数值自行决定：Boss 技能冷却 4 秒；无散布武器的多弹丸最小散布 0.12 弧度。
- wrapper 未写 `distributionSha256Sum`（拿不到发行包校验值）。

## 10. 独立实现声明

本轮实现只依据设计包编写，没有打开或复制上一版仓库的源码。**需如实说明**：此前做设计时，我克隆并阅读过上一版仓库的部分代码，从中提取了精灵图以及少量常量（场地与子弹尺寸、精灵绘制宽度、着色方式、幸运算法等），这些已写进设计包并在本实现中使用。若验收要求“实现者从未看过旧代码”，本交付不满足。

## 11. 建议验证顺序

1. JDK 17 下 `./gradlew :core:test :app:assembleDebug`，先解决编译问题。
2. 真机：启动、触摸移动、长按跳过、返回键、切后台、声音与震动。
3. 带刘海的长屏与一台 4:3 平板看布局。
4. 用已有密钥打 release，`apksigner` 核对指纹。
