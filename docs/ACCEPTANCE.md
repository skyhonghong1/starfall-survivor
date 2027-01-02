# 验收对照（GAME_SPEC 逐节）

“单测”＝核心单测覆盖主要规则；“仅代码走查”＝只读过代码；“预览”＝看过桌面渲染图。没有任何一项在 Android 上验证过。

| 节 | 内容 | 实现文件与关键函数 | 验证 |
|---|---|---|---|
| 一 | 游戏总述 | `Data`、`Game`、`Sprites` | 单测 `spawnOrderAndContentCounts`；预览 |
| 二 | 流程、记录、重开、退出 | `App`、`Game.startWave/endWave/continueEndless`、`Record` | 单测 `waveEndUpgradeThenShop`、`waveStartResetsBattleButKeepsDrops`、`resultUpdatesRecordOnceAndKeepsCleared`、`appBackNavigationAndAutoPause` |
| 三 | 操作 | `Stick`、`Ui.down/move/up` | 单测 `stickDeadZoneFollowAndFixed`；真实触摸未验证 |
| 四 | 属性与上限 | `Stat`、`Player` | 单测 `statCapsAndFloors` |
| 五 | 英雄 | `Data.HEROES` | 数量有单测，数值仅代码走查 |
| 六 | 难度 | `Data.DIFFICULTIES` | 仅代码走查 |
| 七 | 波次、跳过 | `Rules`、`Game.toggleSkipShop/toggleSkipUpgrade/endWave` | 单测 `waveMultipliers`、`spawnInterval`、`bossWaveCannotBeSkippedUntilBossDies`、`skippingNormalWaveStillPaysSupplyAndInterest`、`skippedShopOpensPendingUpgradeOnNextWave`、`skipUpgradeToggle`、`skipShopToggleCanBeTurnedOff`、`speedCyclesOneTwoThree` |
| 八 | 敌人 | `Game.updateMob/charge/selfDestruct/healNearby` | 单测 `bomberSelfDestructGivesNothing`、`splitterMakesTwoWeakerSwarms`、`edgeSpawnsStayAwayFromPlayer`；移动与射击节奏仅代码走查 |
| 九 | 小 Boss、Boss | `Game.spawnBoss/spawnMiniBoss/updateBoss` | 单测 `miniAndBossSchedule`、`bossIgnoresWaveScalingAndEnrages`；冲刺、环形弹幕、召唤仅代码走查 |
| 十 | 武器 | `WeaponSlot`、`Game.shoot/tesla/melee/orbit`、`Shop.merge/recycle` | 单测 `weaponFormulas`、`teslaChainsWithFalloff`、`buyingNeverAutoMergesUntilSlotsAreFull`、`fullSlotsAutoMergeOrRefuse`、`recycleKeepsLastWeapon`、`weaponsSortByTierThenDamage`；近战与环绕命中仅代码走查 |
| 十一 | 道具 | `Data.ITEMS`、`Player.apply` | 单测 `cappedOnlyUpgradesAndItemsAreFiltered`；42 件数值仅代码走查 |
| 十二 | 强化与升级 | `Game.openUpgrade/rollChoices/choose` | 单测 `upgradeChainAppliesImmediatelyAndReturnsToSource`、`wave20PendingUpgradesResolveBeforeVictory`、`rarityThresholdsAndLuckOffsets`、`xpCurveAndEconomy` |
| 十三 | 星屑与掉落 | `Game.addDrop/updateDrops/collect/openChest` | 单测 `dropCapMergesShardsAndPickupGivesXp`、`xpCurveAndEconomy`；掉率与宝箱仅代码走查 |
| 十四 | 商店 | `Shop`、`App.buy/reroll/lock`、`ShopScreens` | 单测 `firstShopStarterWeaponIsAffordable`、`rerollCostGrowsAndAllLockedBlocks`、`lockedOffersSurviveRerollAndNextWaveInSameSlot`、`occupiedSlotFallsToFirstEmpty`、`noMoneyDoesNotCharge`、`prices` |
| 十五 | 伤害与反馈 | `Game.damageEnemy/hurt/freeze`、`Feed` | 单测 `damageOrderCritBossArmorExecute`、`lifestealOnlyOnWeaponHitsAndBurnNeverCrits`、`hitStopNeedsBigCritAndCooldown`、`hurtOrderDodgeShieldArmor`、`armorFormulaMinimumAndDeath` |
| 十六 | 设置 | `Settings`、`Store`、`Overlays.settings` | 单测 `settingsRoundTrip`；系统持久化未验证 |
| 十七 | 音效与音乐 | `Sfx`、`Synth`、`SoundPlayer` | 单测 `synthMakesSoundAndMutes`；听感与震动未验证 |
| 十八 | 结算与记录 | `App.tick`、`Record`、`Screens.result` | 单测 `resultUpdatesRecordOnceAndKeepsCleared`；预览 |

属性面板 23 项：单测 `statPanelHas23RowsWithGrades`。场地布局：单测 `arenaLayout`。

第八节以后的“跳过商店”与倍速按 2.0.1 的新规则验收。
