# 星屑幸存者 · Starfall Survivor

一款原创的横屏竞技场 Roguelite：移动闪避、武器自动攻击、局内升级、波间购物与武器合成。标准模式共 20 波，每 5 波出现一只小型首领，第 10 波为大首领、第 20 波为终极首领；通关后可带当前构筑进入无尽模式，敌人按倍数继续变强。

本项目只借鉴“波次生存 + 自动攻击 + 局内构筑”等通用玩法，不使用《土豆兄弟 / Brotato》的代码、角色、美术、音频、文案或安装包，也不是官方作品。

## 直接游玩

- **单文件网页**：下载根目录的 [`index.html`](index.html)，用手机 Chrome / Edge 横屏打开即可。图片、字体样式、代码与合成音效均已内嵌或程序化生成，无需联网。
- **GitHub Pages**：打开 [https://skyhonghong1.github.io/starfall-survivor/](https://skyhonghong1.github.io/starfall-survivor/) 即可游玩。推送到 `main` 后，`.github/workflows/pages.yml` 会自动部署。
- **Android APK**：到 [Releases](https://github.com/skyhonghong1/starfall-survivor/releases/latest) 下载 `starfall-survivor-1.0.6.apk`（约 250 KB，Android 8.0 / API 26 及以上）。包内已内置同一份 `index.html`，安装后完全离线运行，不申请任何权限，也不联外网。从 1.0.6 起构建使用仓库 secrets 里的固定签名密钥，**之后的新版本可以直接覆盖安装，不需要先卸载**；从 1.0.5 及更早版本升级时需卸载一次，因为旧包用的是每次构建都不同的临时 debug 证书。

## 操作

- 手机：左侧摇杆移动（默认跟随手指，可在设置里改成固定位置并拖到顺手处，本局与重启新局沿用），武器自动锁定最近敌人开火，画面上只有一个摇杆。
- 键盘：WASD / 方向键移动，鼠标指向决定开火方向，空格或 Esc 暂停，F 请求横屏全屏。
- 竖屏会自动暂停；切回横屏后需手动继续，避免突然受击。
- 切到后台、应用退到后台时自动暂停。

## 内容

- 6 名初始角色、3 档难度，全部直接可用，无永久养成或解锁门槛。难度直接改敌人血量、伤害与刷怪密度：轻松 0.65 / 0.45 / 0.75，标准 1.15 / 1.0 / 1.0，困难 1.6 / 1.5 / 1.32。
- 12 种武器，最多同时装备 6 把；同名同阶两把默认**不**自动合成，需在补给站“当前武器”一栏点“合成 ↑”手动升级（最高Ⅳ阶，会二次确认）；六格全满时，购买与现有武器完全相同的同阶武器才会自动合成。回收同样需要确认，回收价直接写在“回收 +N”按钮上，和合成按钮并排。
- 43 件商品、24 类升级；商店支持刷新（每次刷新费用 +1 递增）、单件锁定和星屑经济。
- 10 类普通敌人行为，精英词缀；每 5 波一只小型首领（金色光环，掉落宝箱），每 10 波星骸督军，每 20 波虚空母体，均为分阶段 Boss。
- 敌人血量与伤害随波次线性增长、刷怪数量逐步提高；无尽模式每波额外乘 1.18 倍血量、1.10 倍伤害，刷怪间隔再缩短，越往后越陡。
- 标准 20 波与可延续构筑的无尽模式。
- 补给站左侧与暂停页左侧各有一份完整属性面板（生命、护甲、暴击、拾取、处决等 24 项），战斗画面不显示；正数用红色、负数用绿色标出，一眼看出这局是偏攻还是偏防。移动速度已合成单行，直接显示含加成后的实际数值。
- 纯局内成长；仅保存音量、特效设置和最佳战绩，不保存会影响强度的永久属性。

## 本地验证

游戏已在 Chrome 自动化中完成 113 项回归，覆盖完整波次、小型/大/终极首领节奏、波次与无尽倍率、三档难度系数、升级队列与升级提示弹窗、单件锁定、手动合成、六格满时的自动合成、合成与回收的二次确认、刷新费用 3→4 递增、商店布局（图标前置、每行 3 把武器、可用星屑与标题同行、面板不超出屏幕）、属性面板 24 行与正负配色、移速单行合并、掉落跨波保留、可合成武器微光、固定/跟随摇杆、单指左摇杆、竖屏暂停及 `file://` 离线运行；结果为 **113 通过 / 0 失败 / 0 浏览器运行错误**。

另有非无敌自动战斗测试（只会直线绕圈、不闪避弹幕的机器人）：轻松/远航者能通关 20 波（终局 177 血、1092 击杀）；标准/远航者与标准/堡垒分别在第 5、9 波阵亡；困难/赤潮第 2 波阵亡。机器人不会闪避，这个成绩明显低于真人水平，可以用来判断“最低下限”仍然可玩。手机横屏使用移动设备仿真验证，尚未声称覆盖所有实体机型。

## Android 构建

Android 工程是轻量原生 WebView 壳，构建时自动复制根目录 `index.html`，因此网页版与 APK 使用同一份游戏源文件。

环境要求：JDK 17、Android SDK 35。

```powershell
# 未签名测试包
.\android\gradlew.bat -p android :app:assembleDebug
# 正式签名包（先在 android\keystore.properties 填好四项签名参数）
.\android\gradlew.bat -p android :app:assembleRelease
```

输出：`android/app/build/outputs/apk/debug/app-debug.apk` 或 `android/app/build/outputs/apk/release/app-release.apk`。

APK 锁定横屏、离线运行，不申请 Internet 权限。返回键第一次暂停，短时间内再次返回退出。

## 自动发布与签名

1. 推送 `main`：Pages 工作流自动部署网页。
2. 推送 `v1.0.6` 等标签：Android 工作流构建并上传 APK 到对应 Release。发布说明由 Release 正文手动填写具体改动，工作流已关闭 GitHub 自动生成的 changelog，避免 Release 里塞进 “Full Changelog” 链接。
3. 正式签名通过仓库 Actions secrets 提供，密钥和 `keystore.properties` 均不得提交：

| Secret | 内容 |
| --- | --- |
| `STARFALL_KEYSTORE_BASE64` | JKS 文件的 Base64 |
| `STARFALL_STORE_PASSWORD` | keystore 密码 |
| `STARFALL_KEY_ALIAS` | key alias |
| `STARFALL_KEY_PASSWORD` | key 密码 |

四项齐全时工作流只发布一个 release 签名的 `starfall-survivor-<版本>.apk`，并打印证书指纹；缺项时退回到 debug 测试包 `starfall-survivor-<版本>-debug.apk`，不会把 debug 包伪装成正式签名版。

## 许可

代码与项目内原创素材按 [MIT License](LICENSE) 提供。角色 sprite 为本项目原创的 AI 辅助设计，并经过透明通道检查、裁切、压缩和内嵌；其余画面与音效由代码生成。
