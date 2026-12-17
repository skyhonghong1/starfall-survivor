# 星屑幸存者 · Starfall Survivor

一款原创的横屏竞技场 Roguelite：移动闪避、武器自动攻击、局内升级、波间购物与武器合成。标准模式共 20 波，每 5 波出现一只小型首领，第 10 波为大首领、第 20 波为终极首领；通关后可带当前构筑进入无尽模式，敌人按倍数继续变强。

本项目只借鉴“波次生存 + 自动攻击 + 局内构筑”等通用玩法，不使用《土豆兄弟 / Brotato》的代码、角色、美术、音频、文案或安装包，也不是官方作品。

## 直接游玩

- **单文件网页**：下载根目录的 [`index.html`](index.html)，用手机 Chrome / Edge 横屏打开即可。图片、字体样式、代码与合成音效均已内嵌或程序化生成，无需联网。
- **GitHub Pages**：打开 [https://skyhonghong1.github.io/starfall-survivor/](https://skyhonghong1.github.io/starfall-survivor/) 即可游玩。推送到 `main` 后，`.github/workflows/pages.yml` 会自动部署。
- **Android APK**：到 [Releases](https://github.com/skyhonghong1/starfall-survivor/releases/latest) 下载 `starfall-survivor-1.0.4-debug.apk`（约 250 KB，Android 8.0 / API 26 及以上）。这是明确标注的 `debug` 测试包（证书 `CN=Android Debug`），安装时需允许“未知来源应用”。包内已内置同一份 `index.html`，安装后完全离线运行，不申请任何权限，也不联外网。

## 操作

- 手机：左侧摇杆移动；右侧拖动可手动瞄准，武器默认自动锁定最近敌人。
- 键盘：WASD / 方向键移动，鼠标瞄准，空格或 Esc 暂停，F 请求横屏全屏。
- 竖屏会自动暂停；切回横屏后需手动继续，避免突然受击。
- 切到后台、应用退到后台时自动暂停。

## 内容

- 6 名初始角色、3 档难度，全部直接可用，无永久养成或解锁门槛。
- 12 种武器，最多同时装备 6 把；同名同阶两把默认**不**自动合成，需在补给站“当前武器”一栏点“合成 ↑”手动升级（最高Ⅳ阶）；六格全满时，购买与现有武器完全相同的同阶武器才会自动合成。支持回收。
- 43 件商品、24 类升级；商店支持刷新、锁定和星屑经济。
- 10 类普通敌人行为，精英词缀；每 5 波一只小型首领（金色光环，掉落宝箱），第 10、30…波星骸督军，第 20、40…波虚空母体，均为分阶段 Boss。
- 敌人血量与伤害随波次线性增长、刷怪数量逐步提高；无尽模式每波额外乘 1.12 倍血量、1.06 倍伤害，刷怪间隔再缩短。
- 标准 20 波与可延续构筑的无尽模式。
- 补给站左侧与暂停页左侧各有一份完整属性面板（生命、护甲、暴击、拾取、处决等 30 项），战斗画面不显示。
- 纯局内成长；仅保存音量、特效设置和最佳战绩，不保存会影响强度的永久属性。

## 本地验证

游戏已在 Chrome 自动化中完成 77 项回归，覆盖完整波次、小型/大/终极首领节奏、波次与无尽倍率、升级队列、单件锁定、手动合成、六格满时的自动合成、掉落跨波保留、商店与暂停属性面板、可合成武器槽微光、双指触控、竖屏暂停及 `file://` 离线运行；结果为 **77 通过 / 0 失败 / 0 浏览器运行错误**。另有非无敌自动战斗测试，本次改动后轻松难度与堡垒/标准仍能通关 20 波，远航者/标准在第 9 波阵亡、赤潮/困难在第 5 波阵亡。手机横屏使用移动设备仿真验证，尚未声称覆盖所有实体机型。手机横屏使用移动设备仿真验证，尚未声称覆盖所有实体机型。

## Android 构建

Android 工程是轻量原生 WebView 壳，构建时自动复制根目录 `index.html`，因此网页版与 APK 使用同一份游戏源文件。

环境要求：JDK 17、Android SDK 35。

```powershell
.\android\gradlew.bat -p android :app:assembleDebug
```

输出：`android/app/build/outputs/apk/debug/app-debug.apk`。

APK 锁定横屏、离线运行，不申请 Internet 权限。返回键第一次暂停，短时间内再次返回退出。

## 自动发布与签名

1. 推送 `main`：Pages 工作流自动部署网页。
2. 推送 `v1.0.4` 等标签：Android 工作流构建并上传 APK 到对应 Release。发布说明由 Release 正文手动填写具体改动，工作流已关闭 GitHub 自动生成的 changelog，避免 Release 里塞进 “Full Changelog” 链接。
3. 如需正式签名包，在仓库 Actions secrets 中配置以下四项；密钥和 `keystore.properties` 均不得提交：

| Secret | 内容 |
| --- | --- |
| `STARFALL_KEYSTORE_BASE64` | JKS 文件的 Base64 |
| `STARFALL_STORE_PASSWORD` | keystore 密码 |
| `STARFALL_KEY_ALIAS` | key alias |
| `STARFALL_KEY_PASSWORD` | key 密码 |

签名配置不完整时，工作流仍会生成可安装的 debug 测试 APK，但不会把它伪装成正式签名版。

## 许可

代码与项目内原创素材按 [MIT License](LICENSE) 提供。角色 sprite 为本项目原创的 AI 辅助设计，并经过透明通道检查、裁切、压缩和内嵌；其余画面与音效由代码生成。
