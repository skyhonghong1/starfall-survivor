# 星屑幸存者 · Starfall Survivor

一款原创的横屏竞技场 Roguelite：移动闪避、武器自动攻击、局内升级、波间购物与武器合成。标准模式共 20 波，每 5 波出现一只小型首领，第 10 波为大首领、第 20 波为终极首领；通关后可带当前构筑进入无尽模式，敌人按倍数继续变强。

本项目只借鉴“波次生存 + 自动攻击 + 局内构筑”等通用玩法，不使用《土豆兄弟 / Brotato》的代码、角色、美术、音频、文案或安装包，也不是官方作品。

## 直接游玩

- **单文件网页**：下载根目录的 [`index.html`](index.html)，用手机 Chrome / Edge 横屏打开即可。图片、字体样式、代码与合成音效均已内嵌或程序化生成，无需联网。
- **GitHub Pages**：打开 [https://skyhonghong1.github.io/starfall-survivor/](https://skyhonghong1.github.io/starfall-survivor/) 即可游玩。推送到 `main` 后，`.github/workflows/pages.yml` 会自动部署。
- **Android APK**：到 [Releases](https://github.com/skyhonghong1/starfall-survivor/releases/latest) 下载 `starfall-survivor-1.0.9.apk`（约 250 KB，Android 8.0 / API 26 及以上）。包内已内置同一份 `index.html`，安装后完全离线运行，不申请任何权限，也不联外网。从 1.0.6 起构建使用仓库 secrets 里的固定签名密钥，**新版本可以直接覆盖安装，不需要先卸载**；从 1.0.5 及更早版本升级时需卸载一次，因为旧包用的是每次构建都不同的临时 debug 证书。

## 操作

- 手机：左侧摇杆移动（默认跟随手指，可在设置里改成固定位置并拖到顺手处，本局与重启新局沿用），武器自动锁定最近敌人开火，画面上只有一个摇杆。
- 键盘：WASD / 方向键移动，**空格或 Esc 暂停/继续**，**F 请求横屏全屏**（与“全屏横屏”按钮同一套逻辑）。
- **攻击方式固定为自动索敌**：无论手机还是电脑，武器只会朝最近的敌人开火，鼠标位置不参与瞄准，设置里也没有任何切换开关。
- 竖屏会自动暂停；切回横屏后需手动继续，避免突然受击。
- 切到后台、应用退到后台时自动暂停。

## 内容

- 6 名初始角色、3 档难度，全部直接可用，无永久养成或解锁门槛。难度直接改敌人血量、伤害与刷怪密度：轻松 0.65 / 0.45 / 0.75，标准 1.10 / 0.95 / 1.00，困难 1.55 / 1.45 / 1.30。
- **每波开场满血**：一波结束（进入补给站前）就把生命值回满，下一波永远以满血状态进场，波内的掉血只影响当波。
- 12 种武器，最多同时装备 6 把；同名同阶两把默认**不**自动合成，需在补给站“当前武器”一栏点“合成 ↑”手动升级（最高Ⅳ阶，会二次确认）；六格全满时，购买与现有武器完全相同的同阶武器才会自动合成。回收同样需要确认，回收价直接写在“回收 +N”按钮上，和合成按钮并排。
- 43 件商品、24 类升级；商店支持刷新（每次刷新费用 +1 递增）、单件锁定和星屑经济。
- 10 类普通敌人行为，精英词缀；每 5 波一只小型首领（金色光环，掉落宝箱），每 10 波星骸督军，每 20 波虚空母体，均为分阶段 Boss。Boss 血量过半进入二阶段；波次超时后进入狂暴，移动与冲锋速度 ×1.3、攻击冷却 ×0.77，狂暴不是只有提示文字的装饰。
- 敌人血量与伤害随波次线性增长、刷怪数量逐步提高；无尽模式每波额外乘 1.18 倍血量、1.10 倍伤害，刷怪间隔再缩短，越往后越陡。
- 标准 20 波与可延续构筑的无尽模式。
- 补给站左侧与暂停页左侧各有一份完整属性面板（生命、护甲、暴击、拾取、处决等 24 项），战斗画面不显示；正数用红色、负数用绿色标出，一眼看出这局是偏攻还是偏防。移动速度已合成单行，直接显示含加成后的实际数值。处决阈值最高叠到 30%，封顶时面板会标“上限”，避免堆到一刀秒杀。
- 纯局内成长；仅保存音量、特效设置和最佳战绩，不保存会影响强度的永久属性。

## 本地验证

测试就在仓库里，不再依赖作者本机的私有脚本：

```powershell
npm ci
npx playwright install chromium   # 首次需要下载浏览器
npm test                          # node tests/run.mjs，132 项断言
npm run test:braces               # 只检查 <style> 花括号是否配平
```

`tests/run.mjs` 会自动起一个随机端口的静态服务，用 Playwright 驱动 Chromium 跑完整回归；没有 Playwright 时可以用 `PUPPETEER_CORE` 指向本机 `puppeteer-core` 并配 `CHROME_PATH` 复用已装 Chrome。截图与报告写到 `tests/.artifacts/`（已 gitignore）。

覆盖范围：完整波次流水线、小型/大/终极首领节奏与**狂暴倍率**、波次与无尽倍率、三档难度系数、升级队列与升级提示弹窗、单件锁定与跨波保留、手动合成、六格满时的自动合成、合成与回收的二次确认、刷新费用 3→4 递增、商店布局（图标前置、每行 3 把武器、可用星屑与标题同行、面板不超出屏幕）、属性面板 24 行与正负配色、**处决阈值 30% 上限**、移速单行合并、掉落跨波保留、可合成武器微光、固定/跟随摇杆、单指左摇杆、竖屏暂停、**空格暂停 / F 全屏**、**667×375 与 700×900 的媒体查询生效性**、**鼠标位置不改变开火方向**、**每波满血进场**、`file://` 离线运行，以及密集波次的实体上限。当前结果：**132 通过 / 0 失败 / 0 浏览器运行错误**。

`.github/workflows/ci.yml` 在每次推 `main` 和每个 PR 上跑同一套测试，`pages.yml` 的部署面也 `needs: test`，测试红了不会发版。

另有非无敌自动战斗测试（只会直线绕圈、不闪避弹幕的机器人）：轻松/远航者通关 20 波（终局 197 血、1166 击杀）；标准/远航者与标准/堡垒都在第 9 波阵亡；困难/赤潮第 4 波阵亡。机器人不会闪避，这个成绩明显低于真人水平，可以用来判断“最低下限”仍然可玩。手机横屏使用移动设备仿真验证，尚未声称覆盖所有实体机型。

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

版本号只有一个源头：`index.html` 里的 `const VERSION`。Android 的 `versionName` / `versionCode` 由构建时传入，`versionCode` 按 `主.次.修订 → 主*10000+次*100+修订` 自动换算，不再手改 `build.gradle`；标签和页面版本不一致时工作流直接失败。

1. 推送 `main`：`ci.yml` 先跑测试，`pages.yml` 的部署面 `needs: test`，测试通过才部署网页。
2. 推送 `v1.0.9` 等标签：Android 工作流构建并上传 APK 到对应 Release，构建完用 `apksigner verify --print-certs` 打印证书指纹（`minSdk 26` 的包只有 v2/v3 签名，`keytool -printcert -jarfile` 读不到）。发布说明由 Release 正文手动填写具体改动，工作流已关闭 GitHub 自动生成的 changelog，避免 Release 里塞进 “Full Changelog” 链接。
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
