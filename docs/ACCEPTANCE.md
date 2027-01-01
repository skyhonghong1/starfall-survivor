# 验收对照清单（v2.0.0）

对应 `docs/GAME_SPEC.md`（规则，最高优先级）与 `docs/design/UI_SPEC.md`（界面与操作）。

验证方式说明：
- **单测**：`./gradlew :app:testDebugUnitTest` 已通过（48 项，见 `app/src/test/java/com/starfall/survivor/core/`）。
- **走查**：对照源码逐段核对过实现，但本环境没有 Android 真机 / 模拟器，**没有实机运行过**。

## 规则逐节对照

| 规格 | 实现位置 | 状态 |
|---|---|---|
| 一、游戏是什么（原生、离线、无联网、无账号广告内购） | `AndroidManifest.xml`（仅 VIBRATE）、`GameView` / `core` 纯本地 | 走查；CI 校验无 INTERNET 权限、APK 内无 WebView 调用 |
| 二、游戏流程（主菜单→选角→战斗→升级→商店→下一波→结算；切后台/失焦/竖屏自动暂停） | `Game.kt` 状态机、`MainActivity.onPause/onWindowFocusChanged`、`GameView.onSizeChanged` | 流程单测 + 走查；真机未验证 |
| 三、操作方式（摇杆跟随/固定、双指互不打断、返回逐层） | `GameView` 触控（pointer id 绑定）、设置 `stick` 持久化、`onBack` 顺序、`applyGestureExclusion` | 走查；触控与返回手势真机未验证 |
| 四、玩家属性（23 项、上限、颜色等级） | `Game.statRows()`、`STAT_CAPS`、`UiDraw.statRow` | 单测（行数/分组/上限/等级/文案） |
| 五、英雄 6 名 | `Data.HEROES`、`applyMods` | 单测（初始属性、专属初始武器） |
| 六、难度 3 档 | `Data.DIFFICULTIES` | 单测（倍率表） |
| 七、波次规则（血量/伤害/刷怪间隔倍率、Boss 波、小 Boss 波、跳过商店/跳过升级） | `waveHpScale`/`waveDamageScale`/`waveSpawnGap`、`endWave`、`requestSkipShop`、`toggleSkipLevelUp`、`showResult`/`continueEndless` | 单测（倍率、倒计时、跳过规则、Boss 波不清波、第 20 波判胜、待选强化链） |
| 八、敌人 10 种（数值表、生成倍率、精英词缀、AI） | `Data.ENEMIES`、`spawnEnemy`、`availableEnemies`、`updateEnemies` | 单测（数值/倍率/解锁列表/自爆/裂殖体分裂）；AI 走查 |
| 九、小 Boss 与 Boss（生成波次、类型循环、属性、狂暴、二阶段、无尽缩放） | `spawnBoss`、`spawnMiniBoss`、`updateBoss`、`updateSpawning` | 单测（Boss1/Boss2/小 Boss 类型循环/无尽缩放/狂暴计时）；技能走查 |
| 十、武器 12 把（I–IV 阶倍率、价格、合成、回收、排序） | `Data.WEAPONS`、`weaponStats`、`buyOffer`、`mergeWeapon`、`recycleWeapon`、`weaponOrder` | 单测（属性/价格/合成/回收/排序） |
| 十一、道具 42 件（稀有度、价格、满上限过滤） | `Data.ITEMS`、`itemPrice`、`allCapped` | 单测（价格公式、满属性过滤） |
| 十二、强化 23 种与升级（稀有度、幸运偏移、三选一、立即生效、多次待选） | `rollRarity`、`rollUpgrades`、`chooseUpgrade`、`applyMods` | 单测（经验曲线、多级待选、立即生效、跳过升级保留、预览文案、幸运分布） |
| 十三、星屑、掉落与拾取（同币同经验、三类型、保底、上限 400） | `gainXp`、`spawnDrop`、`collectDrop`、`updateDrops` | 单测（拾取/治疗/宝箱/400 上限合并）；吸附手感走查 |
| 十四、商店（4 格、新手特惠、刷新费用、锁定跨波、余额不足、满栏提示） | `makeShop`、`rollShop`、`rerollShop`、`toggleLock`、`nextWave`、`buyOffer` | 单测（新手价、刷新、买卖拒绝、锁定跨波、卡槽冲突） |
| 十五、战斗与伤害（敌人受伤顺序、玩家受伤顺序、顿帧与反馈） | `damageEnemy`、`hurtPlayer`、`fireMelee`、`fireTesla`、`updateOrbitWeapon`、`updateBullets`、`explodeBullet` | 单测（暴击/Boss 加成/重甲/处决/吸血/灼烧不暴击；闪避→护盾→护甲→承受伤害→最小 1→死亡；电弧 3 跳递减；近战扇形击退；环绕冷却；火箭溅射 70%）；顿帧/震屏走查 |
| 十六、设置（音量/静音/音乐/震动/摇杆/位置/特效，持久化） | `Settings`、`GameView.loadPersisted/saveSettings`、`UiDraw` 设置页 | 走查；真机未验证 |
| 十七、音效与音乐（必须存在的音效事件、五声音阶 BGM） | `AudioEngine`、`GameEvents.tone` | 走查；音频未实听 |
| 十八、结算与最佳记录（胜利/失败、新纪录、继续无尽、通关标记保留） | `showResult`、`continueEndless`、`BestRecord` | 单测（各分支） |

## 设计包 `docs/RULE_ISSUES.md` 的 13 条取舍

全部按“默认”列实现，详见根目录 `README.md` 与 Release 说明。其中第 1、2 条已写单元测试（`CoreAndShopTest`、`WaveAndBossTest`）。

## 实现说明与偏差

1. **内置字体**：`app/src/main/assets/fonts/` 为 Noto Sans CJK SC 的 643 字符子集（常规 + 粗体），由 `tools/subset_font.py` 从系统 `fonts-noto-cjk` 生成。所有界面文案来自 `app/src/main/java/**/*.kt` 的字符串字面量，均包含在子集内；如果运行期出现未收录字符会回退到系统缺字字形。
2. **应用图标**：新增自适应图标（深紫底 + 金色星屑 + 青色伴星），替换掉开发期的系统占位图标。
3. **无障碍**：画面由单个 `Canvas` 自绘，没有为按钮建立 Android 无障碍节点树，TalkBack 用户无法按控件遍历——未达到 `UI_SPEC.md` §4 “图标按钮带无障碍名称”的要求，列为已知限制。
4. **道具 / 强化图标**：按 `UI_SPEC.md` §6 允许的方式按效果类别复用图标，没有为 42 件道具和 23 种强化逐个绘制。
5. **手势排除区域**：`applyGestureExclusion` 在 API 29+ 把左半屏中部 200dp 高的区域排除在系统边缘返回手势外（系统对每侧高度的上限即 200dp）。

## 未验证项（本环境没有 Android 设备或模拟器）

以下项目只完成了代码走查或编译级检查，**没有在真机上确认**，发布说明中已如实标注：

- 在 16:9、19.5:9、20:9 及挖孔屏上的实际排版与安全区（`MainActivity` 已设置 `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`，`GameView` 使用 `k = height / 390f` 缩放虚拟坐标）。
- 双指操作（摇杆 + 按钮同时）、固定摇杆位置保存与恢复。
- 震动强度与时机；`AudioTrack` 音频延迟、音量与音乐循环。
- 系统返回手势（Android 13+ `OnBackInvokedDispatcher` 与旧版 `onBackPressed` 两条路径）。
- 切后台 / 失去焦点 / 竖屏自动暂停，竖屏转回后需手动继续。
- 真机上的帧率与内存占用（`Choreographer` 固定 1/60 步长，最多补 6 步；精灵按需缓存）。
- 系统“减弱动态效果”开关对抖动/脉动的影响。
