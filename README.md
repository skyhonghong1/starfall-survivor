# 星屑幸存者 · Starfall Survivor

一款原创的横屏竞技场 Roguelite：移动闪避、武器自动攻击、局内升级、波间购物与武器合成。标准模式共 20 波，每 5 波出现一只小型首领，第 10 波为大首领、第 20 波为终极首领；通关后可带当前构筑进入无尽模式，敌人按倍数继续变强。

本项目只借鉴“波次生存 + 自动攻击 + 局内构筑”等通用玩法，不使用《土豆兄弟 / Brotato》的代码、角色、美术、音频、文案或安装包，也不是官方作品。

> **v2.0.0 是原生 Android 重写版**：Kotlin + Canvas 自绘，不再包含网页 / WebView。旧的网页版（v1.4.0 及更早）源码保留在 git 历史与 tag `v1.4.0` 中，`main` 分支现在是原生 Android 工程。

## 下载与安装

- **Android APK**：到 [Releases](https://github.com/skyhonghong1/starfall-survivor/releases/latest) 下载最新版 `starfall-survivor-2.0.0.apk`（约 2.3 MB）。
- **系统要求**：Android 8.0（API 26）及以上，横屏，任意 CPU 架构（纯 Kotlin，无 native 库）。
- **覆盖安装**：包名 `com.starfall.survivor`、签名证书、versionCode `20000` 与旧版一致（同一签名密钥），可以直接覆盖安装 v1.4.0 及更早版本，无需卸载。
- **权限**：只申请 `VIBRATE`（震动）；不申请联网权限，无账号、广告、内购，完全离线。
- **存档说明**：2.0.0 不读取旧 WebView 版的最佳记录与设置，升级后这两项从零开始（游戏局内进度本来就不存盘）。2.0.0 自己的最佳记录与设置保存在 SharedPreferences `starfall_v2` 中，后续版本会继续沿用。

## 界面预览

以下为设计包中的**设计原型截图**（`docs/screens/`，由 `docs/design/prototype.html` 生成，用于对照版式，不是真机实拍）：

| 主菜单 | 战斗 | 商店 | 升级 |
|---|---|---|---|
| ![主菜单](docs/screens/menu.png) | ![战斗](docs/screens/battle.png) | ![商店](docs/screens/shop.png) | ![升级](docs/screens/upgrade.png) |

| 选角 | 暂停 | 设置 | 属性/武器面板 |
|---|---|---|---|
| ![选角](docs/screens/select.png) | ![暂停](docs/screens/pause.png) | ![设置](docs/screens/settings.png) | ![武器操作](docs/screens/weapon.png) |

更多截图（Boss 战、胜利、失败、确认弹窗、摇杆放置、竖屏提示）在 `docs/screens/`。

## 操作方式

- **移动**：在屏幕左半区按下并拖动（跟随模式，圆心=按下点）；设置里可切到固定摇杆位置。摇杆只记自己的手指，另一根手指点按钮不会打断移动。
- **战斗**：武器自动攻击最近敌人，无需手动攻击。
- **升级**：经验满后弹出三选一，整张卡可点；选完显示“已获得”1.8 秒（可点击关闭），不阻塞连续选择。
- **商店**：每波结束进入。只有每张商品卡的“购买”和锁按钮响应；买不起时按钮变灰但可点，会抖动并提示“余额不足，请上转转”。底部武器栏点武器弹出操作面板（合成 II–IV 阶 / 转转回收），回收与升级都要二次确认。
- **跳过升级**：右翼开关，开启后升级不再弹窗，但未选次数会保留，按钮显示 `跳过升级(N)`；关闭时若还有待选次数会立刻弹出升级。
- **跳过商店**：右翼按钮，需**长按 600ms**（有进度条，松手取消）。普通波 / 小 Boss 波：长按后立即结束本波（照发波次补给与利息）进入下一波，不经过商店；Boss 波且 Boss 存活：只记录“打完后跳过”，击杀 Boss 后才生效。
- **暂停**：右翼暂停按钮；切后台、窗口失去焦点、屏幕变竖屏时自动暂停（竖屏转回需手动继续）。
- **返回手势 / 返回键**：按层级逐层返回——弹窗 → 关闭最上层；战斗 → 暂停；暂停 → 继续；商店/升级 → 打开设置；结算/选角 → 主菜单；主菜单 → 退出。

完整界面与交互规则见 `docs/design/UI_SPEC.md`。

## 规则简介

- **英雄与难度**：6 名英雄（远航者、堡垒、流光、拾星者、赤潮、织光者）各有不同的初始属性修正与初始武器；3 个难度（轻松 / 标准 / 困难）分别调整敌人血量、伤害、刷怪密度与星屑奖励。
- **武器**：12 把武器，4 个阶级（I–IV），同名同阶可在武器栏手动合成，最高 IV 阶；同名不同阶不会自动合成。武器栏最多 6 格。
- **道具与强化**：42 件道具（4 档稀有度）、23 种强化；道具与强化按 `tokens.json` 的五维属性与上限生效，上限为：闪避 60%、暴击率 80%、生命偷取 50%、处决阈值 30%、幸运 75 点。
- **经济**：星屑同时是货币与经验；每波结束发放波次补给（收获 × (1+经济)）和利息（每波结算后按当前星屑，上限 50）。商店价格随波次上涨，刷新费用 2 + 波次 + 已刷新次数。
- **掉落**：星屑、治疗、宝箱掉落会留在场上，未拾取会跨波保留直到拾取（最多 400 个，超出时额外星屑合并）。
- **敌人**：10 种普通敌人（追猎者、群虫、孢子弹手、突击兽、重壳、裂殖体、熔爆囊、修复祭司、虚空狙击体、环流卫士）+ 2 个 Boss（星骸督军、虚空母体）+ 每 5 波的小 Boss；波次越高血量、伤害、速度越高，第 21 波起按 1.18 / 1.1 倍率继续增长。
- **Boss 规则**：Boss 波倒计时归零后 Boss 狂暴（移动与冲刺速度 ×1.3、技能冷却 ×0.77、刷怪间隔 ×0.65），必须击杀 Boss 才结束；血量低于 50% 进入二阶段；第 20 波击杀 Boss 后通关并可选择继续无尽（直接进入第 21 波）。

逐条数值与边界规则见 [`docs/GAME_SPEC.md`](docs/GAME_SPEC.md)；设计包提出的 13 个规格疑问及本实现采用的默认取舍见 [`docs/RULE_ISSUES.md`](docs/RULE_ISSUES.md)。

## 本版（2.0.0）实现要点

- **原生自绘**：`MainActivity` + 单个 `GameView`（`Choreographer` 固定 1/60 步长，最多补 6 步），Canvas 直接绘制整个世界与全部界面；无 WebView、无 HTML/JS。
- **结构分层**：`core/` 为纯 Kotlin 规则核心（数据表 `Data.kt`、模型 `Models.kt`、游戏逻辑 `Game.kt`），不依赖 Android，可直接 JVM 单元测试；`render/` 负责战场绘制与精灵缓存；`ui/` 负责主题、布局、各界面与控件；`audio/` 为程序化合成音频（`AudioTrack`，无音频资源文件）。
- **配色与版式**：深紫底 + 琥珀星屑 / 青信号 / 珊瑚红生命 / 绿锁定；所有面板与按钮切掉左上、右下角（“晶面”）；844×390 虚拟坐标等比缩放，左右翼仪表，场地 1600×900 居中。
- **字体**：内置 Noto Sans CJK SC 子集（常规 + 粗体，643 个字符，SIL OFL 1.1），不依赖设备字体；见 `tools/subset_font.py`。
- **平台能力**：沉浸横屏全屏、挖孔安全区、屏幕常亮、双指触控、震动、返回手势逐层处理、后台 / 失焦 / 竖屏自动暂停、系统“减弱动态效果”时降低抖动与脉冲。
- **自适应图标**：`res/mipmap-anydpi-v26/ic_launcher.xml`（深紫底 + 金色星屑 + 青色伴星）。

## 项目结构

```
app/
  build.gradle                     Android 配置（applicationId com.starfall.survivor，versionName 2.0.0）
  src/main/AndroidManifest.xml     仅 VIBRATE 权限；横屏全屏
  src/main/assets/sprites/*.webp   8 张沿用旧版的精灵图
  src/main/assets/fonts/           Noto Sans SC 子集 + OFL.txt
  src/main/java/com/starfall/survivor/
    MainActivity.kt                沉浸全屏、返回手势、生命周期
    GameView.kt                    View + 游戏循环 + 多点触控输入 + 设置持久化
    core/                          纯 Kotlin 规则核心（Data/Models/Game/Format）
    render/                        WorldRenderer/SpriteBank
    ui/                            Theme/Layout/UiDraw/Overlay
    audio/                         AudioEngine
  src/test/java/.../core/          JVM 单元测试（48 项）
docs/
  GAME_SPEC.md                     规则规格（最高优先级）
  RULE_ISSUES.md                   规格问题与默认取舍
  ACCEPTANCE.md                    规格逐节对照与未验证项
  design/UI_SPEC.md, tokens.json, prototype.html
  screens/*.png                    设计原型截图
tools/subset_font.py              重新生成内置字体子集
.github/workflows/android.yml     单测 → 构建 → 签名校验 → tag 时发布 Release
```

## 构建与测试

环境：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0（Gradle 由 wrapper 自动下载 8.9）。

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk

# 单元测试（48 项，约 1 分钟）
./gradlew :app:testDebugUnitTest

# Debug 包
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

# Release 包（需要签名）
./gradlew :app:assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

**Release 签名**：在仓库根目录创建 `keystore.properties`（已被 `.gitignore` 忽略，切勿提交）：

```properties
storeFile=/absolute/path/to/starfall-release.keystore
storePassword=******
keyAlias=starfall
keyPassword=******
```

没有该文件时 `assembleRelease` 产出未签名包；CI 会从仓库 secrets（`STARFALL_KEYSTORE_BASE64`、`STARFALL_STORE_PASSWORD`、`STARFALL_KEY_ALIAS`、`STARFALL_KEY_PASSWORD`）解码 keystore 并校验签名证书 SHA-256 必须为 `5046bd1b…63189d8e`（与 v1.4.0 相同），否则构建失败。

**重新生成字体子集**（界面新增了未收录的汉字时）：

```bash
python3 tools/subset_font.py   # 需要 fonttools 与系统 Noto Sans CJK TTC
```

## 发版流程

1. 同步修改 `app/src/main/java/com/starfall/survivor/core/Data.kt` 的 `VERSION` 与 `app/build.gradle` 的默认 `appVersionName`。
2. 提交并推送 `main`，等待 Actions 的单测与构建通过。
3. 打 tag（如 `v2.0.1`）并推送：`.github/workflows/android.yml` 会重新跑单测、构建签名 Release APK、校验包名/版本/权限/证书指纹，并把 `starfall-survivor-<版本>.apk` 发布到 GitHub Releases（发布说明逐条列出改动，不自动生成 Full Changelog）。

## 第三方与许可

- 项目代码：MIT，见 [`LICENSE`](LICENSE)。
- 内置字体：Noto Sans CJK SC 子集，SIL Open Font License 1.1（`app/src/main/assets/fonts/OFL.txt`）。
- 其他依赖与素材说明见 [`THIRD_PARTY.md`](THIRD_PARTY.md)。

## 已知限制（2.0.0）

- 本版本在无 Android 真机/模拟器的环境构建，只完成了编译、48 项 JVM 单测和 APK 签名/元数据校验；真机上的触控手感、震动、音频、返回手势、不同长宽比排版尚未实测，细节见 [`docs/ACCEPTANCE.md`](docs/ACCEPTANCE.md)。
- 界面为自绘 Canvas，未接入 Android 无障碍节点树（TalkBack 焦点遍历不可用）。
- 旧网页版的 GitHub Pages 站点（`https://skyhonghong1.github.io/starfall-survivor/`）不再更新；其源码可在 tag `v1.4.0` 查看。
