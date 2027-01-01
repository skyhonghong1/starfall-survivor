package com.starfall.survivor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TestEvents : GameEvents {
    val toasts = ArrayList<Pair<String, Boolean>>()
    val tones = ArrayList<String>()
    var vibes = 0
    var states = 0
    var settingsSaves = 0
    var bestSaves = 0
    override fun tone(freq: Double, dur: Double, type: String, vol: Double, slide: Double, channel: String) { tones.add(channel) }
    override fun toast(msg: String, bad: Boolean) { toasts.add(msg to bad) }
    override fun vibrate(ms: Long) { vibes++ }
    override fun stateChanged() { states++ }
    override fun saveSettings() { settingsSaves++ }
    override fun saveBest() { bestSaves++ }
    fun lastToast(): String = toasts.lastOrNull()?.first ?: ""
    fun clearToasts() = toasts.clear()
}

fun newGame(seed: Long = 12345L): Pair<Game, TestEvents> {
    val ev = TestEvents()
    return Game(ev, seed) to ev
}

class CoreFormulasTest {
    @Test fun waveScaling() {
        val (g, _) = newGame()
        assertEquals(1.0, g.waveHpScale(1), 1e-9)
        assertEquals(1.0 + 9 * 0.13, g.waveHpScale(10), 1e-9)
        assertEquals(3.47, g.waveHpScale(20), 1e-9)
        assertEquals(3.47 * 1.18, g.waveHpScale(21), 1e-9)
        assertEquals(3.47 * 1.18 * 1.18, g.waveHpScale(22), 1e-9)
        assertEquals(1.04, g.waveDamageScale(1), 1e-9)
        assertEquals(1.8, g.waveDamageScale(20), 1e-9)
        assertEquals(1.8 * 1.1, g.waveDamageScale(21), 1e-9)
        assertEquals(1.05 - 0.028, g.waveSpawnGap(1), 1e-9)
        assertEquals(1.05 - 20 * 0.028, g.waveSpawnGap(20), 1e-9)
        assertEquals((1.05 - 21 * 0.028) * 0.96, g.waveSpawnGap(21), 1e-9)
        assertEquals(0.12 * 0.4, g.waveSpawnGap(60), 1e-9)
        assertEquals(0.12 * 0.4, g.waveSpawnGap(120), 1e-9)
        assertTrue(g.isBossWave(10)); assertTrue(g.isBossWave(20)); assertTrue(g.isBossWave(30))
        assertFalse(g.isBossWave(5)); assertFalse(g.isBossWave(15))
        assertTrue(g.isMiniWave(5)); assertTrue(g.isMiniWave(15)); assertTrue(g.isMiniWave(105))
        assertFalse(g.isMiniWave(10)); assertFalse(g.isMiniWave(20)); assertFalse(g.isMiniWave(3))
    }

    @Test fun waveDurationsAndReset() {
        val (g, _) = newGame()
        g.startRun(0, 1)
        assertEquals(14, g.p!!.nextXp)
        assertEquals(1, g.run!!.wave)
        assertEquals(Screen.PLAYING, g.state)
        assertEquals(22.6, g.run!!.waveDuration, 1e-9)
        val p = g.p!!
        g.spawnDrop("shard", 100.0, 100.0, 5.0)
        g.spawnEnemy("chaser", 300.0, 300.0)
        p.hp = 10.0; p.invuln = 0.0; p.shieldMax = 2.0; p.shield = 0.0
        g.startWave(10)
        assertEquals(65.0, g.run!!.waveDuration, 1e-9)
        assertEquals(p.maxHp, p.hp, 1e-9)
        assertEquals(2.0, p.shield, 1e-9)
        assertEquals(1.0, p.invuln, 1e-9)
        assertEquals(Data.WORLD_W / 2, p.x, 1e-9)
        assertEquals(Data.WORLD_H / 2, p.y, 1e-9)
        assertTrue(g.enemies.isEmpty())
        assertEquals(1, g.drops.size)
        assertTrue(g.settings.fx == "high" && g.isHighFx && !g.lowFx)
        g.startWave(21)
        assertEquals(34.0, g.run!!.waveDuration, 1e-9)
    }

    @Test fun heroAndDifficultyTables() {
        assertEquals(6, Data.HEROES.size)
        assertEquals(3, Data.DIFFICULTIES.size)
        assertEquals(12, Data.WEAPONS.size)
        assertEquals(42, Data.ITEMS.size)
        assertEquals(23, Data.UPGRADES.size)
        assertEquals(10, Data.ITEMS.count { it.rarity == 0 })
        assertEquals(13, Data.ITEMS.count { it.rarity == 1 })
        assertEquals(10, Data.ITEMS.count { it.rarity == 2 })
        assertEquals(9, Data.ITEMS.count { it.rarity == 3 })
        assertEquals(10, Data.UPGRADES.count { it.rarity == 0 })
        assertEquals(7, Data.UPGRADES.count { it.rarity == 1 })
        assertEquals(6, Data.UPGRADES.count { it.rarity == 2 })
        assertTrue(Data.ITEMS.all { it.price == 18 + it.rarity * 17 })
        val (g, _) = newGame()
        g.startRun(1, 1)
        val p = g.p!!
        assertEquals("bastion", p.heroId)
        assertEquals(155.0, p.maxHp, 1e-9)
        assertEquals(155.0, p.hp, 1e-9)
        assertEquals(4.0, p.armor, 1e-9)
        assertEquals(-0.12, p.speedPct, 1e-9)
        assertEquals("axe", p.weapons[0].id)
        g.startRun(2, 0)
        assertEquals(95.0, g.p!!.maxHp, 1e-9)
        assertEquals(0.18, g.p!!.speedPct, 1e-9)
        g.startRun(3, 2)
        assertEquals(40.0, g.p!!.luck, 1e-9)
        assertEquals(100.0, g.p!!.maxHp, 1e-9)
    }

    @Test fun itemPriceAndWeaponStats() {
        val (g, _) = newGame()
        g.startRun(0, 1)
        g.run!!.wave = 2
        assertEquals(21, g.itemPrice(Data.item("alloy")))
        assertEquals(21, g.itemPrice(Data.item("scope")))
        g.run!!.wave = 4
        assertEquals(Math.round((52 + 6.0) * 1.2).toInt(), g.itemPrice(Data.item("orbital")))
        g.run!!.wave = 1
        assertEquals(Math.round((18 + 1.5) * 1.0).toInt(), g.itemPrice(Data.item("alloy")))
        val p = g.p!!
        p.damagePct = 0.5; p.attackSpeed = 0.25; p.rangePct = 0.2; p.extraProjectiles = 2.0
        p.pierce = 3.0; p.chain = 2.0; p.orbit = 1.0
        val pulse = g.weaponStats(g.makeWeapon("pulse", 0))
        assertEquals(18.0 * 1.5, pulse.damage, 1e-9)
        assertEquals(0.68 / 1.25, pulse.cooldown, 1e-9)
        assertEquals(560.0 * 1.2, pulse.range, 1e-9)
        assertEquals(3, pulse.pellets) // every projectile weapon is "shot" type -> +2 extra projectiles
        assertEquals(3, pulse.pierce)
        val sg = g.weaponStats(g.makeWeapon("shotgun", 0))
        assertEquals(5 + 2, sg.pellets)
        val rail = g.weaponStats(g.makeWeapon("rail", 3))
        assertEquals(44.0 * 3.2 * 1.5, rail.damage, 1e-9)
        assertEquals(1.7 * 0.78 / 1.25, rail.cooldown, 1e-9)
        assertEquals(4 + 3, rail.pierce)
        val coil = g.weaponStats(g.makeWeapon("tesla", 1))
        assertEquals(3 + 2, coil.chain)
        val blade = g.weaponStats(g.makeWeapon("blade", 2))
        assertEquals(2 + 2 + 1, blade.count)
        val saw = g.weaponStats(g.makeWeapon("saw", 0))
        assertEquals(1 + 0 + 1, saw.count)
        p.attackSpeed = 100.0
        assertEquals(0.055, g.weaponStats(g.makeWeapon("flame", 0)).cooldown, 1e-9)
    }

    @Test fun rarityRollLuckShiftsDistribution() {
        val (g0, _) = newGame(7L)
        val n = 40000
        var legend0 = 0; var epic0 = 0; var rare0 = 0
        for (i in 0 until n) {
            when (g0.rollRarity(0.0)) { 3 -> legend0++; 2 -> epic0++; 1 -> rare0++ }
        }
        // Expected: 2% / 12% / 29% / 57%
        assertEquals(0.02, legend0.toDouble() / n, 0.006)
        assertEquals(0.12, epic0.toDouble() / n, 0.012)
        assertEquals(0.29, rare0.toDouble() / n, 0.02)
        val (g1, _) = newGame(7L)
        var legendL = 0
        for (i in 0 until n) if (g1.rollRarity(75.0) == 3) legendL++
        assertTrue(legendL > legend0)
        // luck*0.08 shift = 6 points for luck 75
        assertEquals(0.08, legendL.toDouble() / n, 0.008)
    }

    @Test fun formatHelpers() {
        assertEquals("生命 +12", describe(modsOf("maxHp" to 12.0)))
        assertEquals("伤害 +8%", describe(modsOf("damagePct" to 0.08)))
        assertEquals("吸血 +2.5%", describe(modsOf("lifeSteal" to 0.025)))
        assertEquals("幸运 +9%", describe(modsOf("luck" to 9.0)))
        assertEquals("生命 -15", describe(modsOf("maxHp" to -15.0)))
        assertEquals("+50%", pct(0.5))
        assertEquals("-12%", pct(-0.12))
        assertEquals("+2.5%", pctFine(0.025))
        assertEquals("+50%", pctFine(0.5))
        assertEquals("-5%", pctFine(-0.05))
        val sum = weaponSummary(Data.weapon("rail"), 3)
        assertTrue(sum.contains("伤害"))
        assertTrue(sum.contains("穿透"))
        val empty = weaponSummary(Data.weapon("pulse"), 0)
        assertTrue(empty.contains("伤害"))
        assertFalse(empty.contains("穿透"))
        assertFalse(empty.contains("爆炸"))
    }
}

class ExperienceAndUpgradeTest {
    @Test fun xpCurveAndMultiLevel() {
        val (g, _) = newGame()
        g.startRun(1, 1) // bastion: no xp bonus
        val p = g.p!!
        assertEquals(155.0, p.maxHp, 1e-9)
        g.gainXp(13.0)
        assertEquals(1, p.level); assertEquals(0, p.pendingLevels)
        g.gainXp(1.0)
        assertEquals(2, p.level); assertEquals(1, p.pendingLevels)
        assertEquals(0.0, p.xp, 1e-9)
        assertEquals(Math.floor(10 + 2 * 5 + 1.5 * Math.pow(2.0, 1.35)).toInt(), p.nextXp)
        g.gainXp(p.nextXp.toDouble())
        assertEquals(3, p.level); assertEquals(2, p.pendingLevels)
        // huge xp can level several times
        g.gainXp(5000.0)
        assertTrue(p.level >= 6 && p.pendingLevels >= 6)
        // voyager xp gain +10%
        val (g2, _) = newGame()
        g2.startRun(0, 1)
        g2.gainXp(10.0)
        assertEquals(11.0, g2.p!!.xp, 1e-9)
    }

    @Test fun upgradeChoicesAndImmediateEffect() {
        val (g, _) = newGame(99L)
        g.startRun(0, 1)
        val p = g.p!!
        p.pendingLevels = 1
        g.showLevelUp("playing")
        assertEquals(Screen.LEVELUP, g.state)
        assertEquals(3, g.upgradeChoices.size)
        assertEquals(3, g.upgradeChoices.map { it.id }.toSet().size)
        val chosen = g.upgradeChoices[0]
        fun checksum(): Double = p.maxHp + p.damagePct + p.attackSpeed + p.armor + p.rangePct + p.speedPct + p.crit +
            p.regen + p.pickupPct + p.xpGain + p.economy + p.dodge + p.lifeSteal + p.luck + p.harvesting +
            p.extraProjectiles + p.pierce + p.chain + p.orbit + p.shieldMax + p.bossDamage + p.execute + p.interest + p.damageTaken
        val before = checksum()
        g.chooseUpgrade(0)
        val after = checksum()
        assertTrue("upgrade must apply immediately", after != before)
        assertEquals(0, p.pendingLevels)
        assertNotNull(g.gain)
        assertEquals(chosen.name, g.gain!!.name)
        // while gain banner is up, the player is still on the level-up screen
        assertEquals(Screen.LEVELUP, g.state)
        g.afterGain()
        assertNull(g.gain)
        assertEquals(Screen.PLAYING, g.state)
    }

    @Test fun multiplePendingLevelsChainAndReturnStates() {
        val (g, _) = newGame(5L)
        g.startRun(0, 1)
        val p = g.p!!
        p.pendingLevels = 2
        g.showLevelUp("shop")
        g.chooseUpgrade(0)
        assertEquals(1, p.pendingLevels)
        g.afterGain()
        assertEquals(Screen.LEVELUP, g.state)
        assertEquals(3, g.upgradeChoices.size)
        g.chooseUpgrade(1)
        assertEquals(0, p.pendingLevels)
        g.afterGain()
        assertEquals(Screen.SHOP, g.state)

        // victory return state
        p.pendingLevels = 1
        g.showLevelUp("victory")
        g.chooseUpgrade(0)
        p.pendingLevels = 0
        g.afterGain()
        assertEquals(Screen.RESULT, g.state)
    }

    @Test fun upgradePoolSkipsCappedStats() {
        val (g, _) = newGame(3L)
        g.startRun(0, 1)
        val p = g.p!!
        g.applyMods(p, modsOf("dodge" to 0.6, "crit" to 0.8, "lifeSteal" to 0.5, "execute" to 0.3, "luck" to 75.0))
        assertEquals(0.6, p.dodge, 1e-9); assertEquals(0.8, p.crit, 1e-9)
        val cappedOnly = setOf("ucrit", "udodge", "uvamp", "uexec")
        val all = HashSet<String>()
        repeat(200) {
            g.rollUpgrades()
            assertEquals(3, g.upgradeChoices.size)
            for (u in g.upgradeChoices) {
                all.add(u.id)
                assertFalse("capped-only upgrade offered: ${u.id}", u.id in cappedOnly)
            }
        }
        assertTrue(all.any { it == "uhp" })
        // luck capped at 75 -> "幸运信号" (luck only) excluded too
        g.applyMods(p, modsOf("luck" to 20.0))
        assertEquals(75.0, p.luck, 1e-9)
        repeat(100) {
            g.rollUpgrades()
            assertFalse(g.upgradeChoices.any { it.id == "uluck" })
        }
    }

    @Test fun previewValueTextShowsCurrentToAfter() {
        val (g, _) = newGame()
        g.startRun(0, 1)
        val t = g.previewValueText(modsOf("damagePct" to 0.08))
        assertTrue(t.contains("→"))
        assertTrue(t.startsWith("伤害 0% → +8%"))
        val hp = g.previewValueText(modsOf("maxHp" to 12.0))
        assertTrue(hp.contains("生命 125 → 137"))
    }

    @Test fun skipLevelUpRetainsPendingAndVictoryFlow() {
        val (g, ev) = newGame(11L)
        g.startRun(0, 1)
        val p = g.p!!
        g.toggleSkipLevelUp()
        assertTrue(g.run!!.skipLevelUp)
        p.pendingLevels = 3
        g.updateGame(0.016)
        assertEquals(Screen.PLAYING, g.state)
        assertEquals(3, p.pendingLevels)
        // still no level-up screen when gaining more xp
        g.gainXp(200.0)
        val pend = p.pendingLevels
        g.updateGame(0.016)
        assertEquals(Screen.PLAYING, g.state)
        assertEquals(pend, p.pendingLevels)
        // turning it off opens the level-up picker right away
        g.toggleSkipLevelUp()
        assertFalse(g.run!!.skipLevelUp)
        assertEquals(Screen.LEVELUP, g.state)
        assertEquals(3, g.upgradeChoices.size)
        // finish all picks -> back to battle
        while (p.pendingLevels > 0) {
            g.chooseUpgrade(0)
            g.afterGain()
        }
        assertEquals(Screen.PLAYING, g.state)
    }

    @Test fun skipLevelUpSkipsShopPromptAndVictoryPrompt() {
        val (g, _) = newGame(21L)
        g.startRun(0, 1)
        val p = g.p!!
        p.pendingLevels = 2
        g.endWave()
        // normally pending levels open before the shop
        assertEquals(Screen.LEVELUP, g.state)
        g.chooseUpgrade(0); g.afterGain()
        g.chooseUpgrade(0); g.afterGain()
        assertEquals(Screen.SHOP, g.state)
        g.nextWave()
        assertEquals(2, g.run!!.wave)
        g.run!!.skipLevelUp = true
        p.pendingLevels = 2
        g.endWave()
        assertEquals(Screen.SHOP, g.state)
        assertEquals(2, p.pendingLevels)
    }

    @Test fun wave20VictoryWithPendingLevels() {
        val (g, ev) = newGame(31L)
        g.startRun(0, 1)
        val p = g.p!!
        g.startWave(20)
        p.pendingLevels = 1
        g.endWave()
        assertEquals(Screen.LEVELUP, g.state)
        assertEquals("victory", g.returnState)
        g.chooseUpgrade(0)
        g.afterGain()
        assertEquals(Screen.RESULT, g.state)
        assertTrue(g.resultWin)
        assertTrue(g.best.win)
        assertTrue(g.resultEndlessAvailable)
    }

    @Test fun wave20VictorySkipsLevelUpWhenToggleOn() {
        val (g, _) = newGame(32L)
        g.startRun(0, 1)
        val p = g.p!!
        g.startWave(20)
        g.run!!.skipLevelUp = true
        p.pendingLevels = 2
        g.endWave()
        assertEquals(Screen.RESULT, g.state)
        assertTrue(g.resultWin)
        assertEquals(2, p.pendingLevels)
    }
}

class ShopTest {
    private fun shopGame(coins: Double = 100.0): Pair<Game, TestEvents> {
        val (g, ev) = newGame(77L)
        g.startRun(0, 1)
        g.p!!.coins = coins
        g.openShop()
        assertEquals(Screen.SHOP, g.state)
        return g to ev
    }

    @Test fun waveOneStarterOfferIsAffordable() {
        val (g, _) = newGame(1L)
        g.startRun(0, 1)
        g.p!!.coins = 6.3
        g.openShop()
        val o = g.shop!!.offers[0]!!
        assertEquals("weapon", o.kind)
        assertEquals(0, o.tier)
        assertEquals(6, o.cost)
        assertTrue(g.p!!.coins >= o.cost)
        // offer still respects 10 cap when rich
        val (g2, _) = newGame(1L)
        g2.startRun(0, 1)
        g2.p!!.coins = 999.0
        g2.openShop()
        val o2 = g2.shop!!.offers[0]!!
        assertEquals(10, o2.cost)
    }

    @Test fun itemAndWeaponPriceFormulas() {
        val (g, _) = newGame(2L)
        g.startRun(0, 1)
        g.run!!.wave = 3
        // direct formula checks via items
        val rare = Data.item("dodge")
        assertEquals(35, rare.price)
        assertEquals(Math.round((35 + 4.5) * 1.1).toInt(), g.itemPrice(rare))
        // weapon price: scan generated offers for a weapon and verify against formula
        val p = g.p!!
        p.luck = 0.0
        repeat(200) {
            val o = g.newOffer()
            if (o.kind == "weapon") {
                val base = Data.weapon(o.refId)
                val expect = Math.round((base.price + 3 * 1.8) * TIER_PRICE[o.tier]).toInt()
                assertEquals(expect, o.cost)
                assertTrue(o.tier in 0..3)
            } else {
                assertEquals(g.itemPrice(Data.item(o.refId)), o.cost)
            }
        }
    }

    @Test fun rerollCostsAndFailures() {
        val (g, ev) = shopGame(100.0)
        g.run!!.wave = 2
        g.shop!!.offers[0] = Offer("item", "alloy", 0, 10)
        g.shop!!.offers[1] = Offer("item", "scope", 0, 10, sold = true)
        g.shop!!.offers[2] = Offer("item", "trigger", 0, 10, locked = true)
        g.shop!!.offers[3] = Offer("item", "magnet", 0, 10)
        assertEquals(4, g.rerollCost())
        val keptLocked = g.shop!!.offers[2]
        assertTrue(g.rerollShop())
        assertEquals(100.0 - 4.0, g.p!!.coins, 1e-9)
        assertEquals(1, g.shop!!.rerolls)
        assertEquals(5, g.rerollCost())
        assertSame(keptLocked, g.shop!!.offers[2])
        assertTrue(g.shop!!.offers[2]!!.locked)
        assertFalse(g.shop!!.offers[1]!!.sold) // sold slot refilled
        assertFalse(g.shop!!.offers[0]!!.sold)

        // insufficient coins
        g.p!!.coins = 1.0
        ev.clearToasts()
        assertFalse(g.rerollShop())
        assertEquals(1.0, g.p!!.coins, 1e-9)
        assertTrue(ev.lastToast().contains("余额不足，请上转转"))
        assertTrue(ev.toasts.last().second)

        // all locked
        g.p!!.coins = 100.0
        for (o in g.shop!!.offers) o!!.locked = true
        ev.clearToasts()
        assertFalse(g.rerollShop())
        assertEquals(100.0, g.p!!.coins, 1e-9)
        assertTrue(ev.lastToast().contains("四个商品都已锁定"))
    }

    @Test fun buyItemAndRejections() {
        val (g, ev) = shopGame(50.0)
        val p = g.p!!
        val hp0 = p.maxHp; val armor0 = p.armor
        g.shop!!.offers[0] = Offer("item", "alloy", 0, 12)
        assertTrue(g.buyOffer(0))
        assertEquals(38.0, p.coins, 1e-9)
        assertTrue(g.shop!!.offers[0]!!.sold)
        assertEquals(hp0 + 15.0, p.maxHp, 1e-9)
        assertEquals(armor0 + 1.0, p.armor, 1e-9)
        assertEquals(1, p.items["alloy"])
        assertTrue(ev.lastToast().contains("获得道具：复合装甲"))
        assertFalse(g.buyOffer(0)) // already sold
        assertEquals(38.0, p.coins, 1e-9)

        // insufficient funds
        p.coins = 5.0
        g.shop!!.offers[1] = Offer("item", "scope", 0, 20)
        ev.clearToasts()
        assertFalse(g.buyOffer(1))
        assertEquals(5.0, p.coins, 1e-9)
        assertFalse(g.shop!!.offers[1]!!.sold)
        assertTrue(ev.lastToast().contains("余额不足，请上转转"))
        assertFalse(g.buyOffer(9))
        assertFalse(g.buyOffer(-1))
    }

    @Test fun buyWeaponsFillMergeAndReject() {
        val (g, ev) = shopGame(200.0)
        val p = g.p!!
        p.coins = 200.0
        // under limit: duplicates are not auto-merged
        g.shop!!.offers[0] = Offer("weapon", "pulse", 0, 10)
        assertTrue(g.buyOffer(0))
        assertEquals(2, p.weapons.size)
        assertEquals("pulse", p.weapons[1].id); assertEquals(0, p.weapons[1].tier)
        assertTrue(ev.lastToast().contains("可在下方手动合成"))

        // fill to 6 without any matching pulse I
        p.weapons.clear()
        p.weapons.add(g.makeWeapon("pulse", 0))
        p.weapons.add(g.makeWeapon("rail", 0))
        p.weapons.add(g.makeWeapon("axe", 0))
        p.weapons.add(g.makeWeapon("blade", 0))
        p.weapons.add(g.makeWeapon("wand", 0))
        p.weapons.add(g.makeWeapon("tesla", 0))
        p.coins = 100.0
        g.shop!!.offers[1] = Offer("weapon", "pulse", 1, 20) // no pulse II exists
        ev.clearToasts()
        assertFalse(g.buyOffer(1))
        assertEquals(100.0, p.coins, 1e-9)
        assertTrue(ev.lastToast().contains("武器栏已满"))
        assertFalse(g.shop!!.offers[1]!!.sold)

        // full + exact match -> auto merge
        g.shop!!.offers[2] = Offer("weapon", "pulse", 0, 15)
        assertTrue(g.buyOffer(2))
        assertEquals(85.0, p.coins, 1e-9)
        assertEquals(6, p.weapons.size)
        assertEquals(1, p.weapons.count { it.id == "pulse" && it.tier == 1 })
        assertEquals(0, p.weapons.count { it.id == "pulse" && it.tier == 0 })
        assertTrue(ev.lastToast().contains("自动合成"))

        // full + match at tier IV cannot merge -> rejected
        p.weapons.clear()
        repeat(5) { p.weapons.add(g.makeWeapon("axe", 0)) }
        p.weapons.add(g.makeWeapon("pulse", 3))
        g.shop!!.offers[3] = Offer("weapon", "pulse", 3, 15)
        p.coins = 50.0
        assertFalse(g.buyOffer(3))
        assertEquals(50.0, p.coins, 1e-9)
    }

    @Test fun lockToggleAndCarryOverToNextWave() {
        val (g, ev) = shopGame(100.0)
        g.shop!!.offers[0] = Offer("item", "alloy", 0, 12)
        g.shop!!.offers[1] = Offer("item", "scope", 0, 14)
        g.shop!!.offers[2] = Offer("item", "coffee", 0, 15)
        g.shop!!.offers[3] = Offer("item", "magnet", 0, 18)
        g.toggleLock(1)
        assertTrue(g.shop!!.offers[1]!!.locked)
        assertTrue(ev.lastToast().contains("已锁定商品"))
        g.toggleLock(1)
        assertFalse(g.shop!!.offers[1]!!.locked)
        assertTrue(ev.lastToast().contains("已解锁"))
        g.toggleLock(1)
        // sold items cannot be locked
        g.shop!!.offers[1]!!.sold = true
        g.toggleLock(1)
        assertTrue(g.shop!!.offers[1]!!.locked) // unchanged

        // lock slot 2 and carry to next wave shop
        g.toggleLock(2)
        val lockedRef = g.shop!!.offers[2]!!
        g.nextWave()
        assertEquals(Screen.PLAYING, g.state)
        assertEquals(2, g.run!!.wave)
        assertNull(g.shop)
        g.endWave() // wave 2 ends -> shop of wave 2 (next wave shop)
        assertEquals(Screen.SHOP, g.state)
        val carried = g.shop!!.offers[2]!!
        assertEquals(lockedRef.refId, carried.refId)
        assertEquals(lockedRef.cost, carried.cost)
        assertTrue(carried.locked)
        assertFalse(g.shop!!.offers.any { it != null && it.sold && it.locked })
        // wave 1 starter special only applies to wave 1
        assertTrue(g.shop!!.offers.indices.all { g.shop!!.offers[it] != null })
    }

    @Test fun carryOverWhenOriginalSlotTaken() {
        val (g, _) = shopGame(100.0)
        // craft two locked offers that both claim slot 0 when the shop is rebuilt
        val a = Offer("item", "alloy", 0, 10, locked = true, slot = 0)
        val b = Offer("item", "scope", 0, 10, locked = true, slot = 0)
        g.run!!.lockedOffers = listOf(a, b)
        g.run!!.wave = 2 // wave 1 always overrides slot 0 with the starter offer
        g.rollShop(true)
        val offers = g.shop!!.offers
        assertEquals("alloy", offers[0]!!.refId)
        assertEquals("scope", offers[1]!!.refId)
        assertTrue(offers[1]!!.locked)
        assertNotNull(offers[2]); assertNotNull(offers[3])
    }

    @Test fun mergeAndRecycleWeapons() {
        val (g, ev) = shopGame(10.0)
        val p = g.p!!
        p.weapons.clear()
        p.weapons.add(g.makeWeapon("pulse", 0))
        p.weapons.add(g.makeWeapon("pulse", 0))
        p.weapons.add(g.makeWeapon("rail", 0))
        assertTrue(g.canMergeAt(0))
        assertTrue(g.canMergeAt(1))
        assertFalse(g.canMergeAt(2))
        assertTrue(g.mergeWeapon(0))
        assertEquals(2, p.weapons.size)
        assertTrue(p.weapons.any { it.id == "pulse" && it.tier == 1 })
        assertFalse(p.weapons.any { it.id == "pulse" && it.tier == 0 })
        assertTrue(ev.lastToast().contains("合成"))
        assertFalse(g.canMergeAt(0))
        assertFalse(g.mergeWeapon(0))
        assertTrue(ev.lastToast().contains("没有第二把同名同阶武器"))

        // tier IV is max
        p.weapons.clear()
        p.weapons.add(g.makeWeapon("pulse", 3))
        p.weapons.add(g.makeWeapon("pulse", 3))
        assertFalse(g.canMergeAt(0))
        assertFalse(g.mergeWeapon(0))
        assertTrue(ev.lastToast().contains("无法继续合成"))

        // recycle value table
        assertEquals(8, g.recycleValue(g.makeWeapon("pulse", 0)))
        assertEquals(14, g.recycleValue(g.makeWeapon("pulse", 1)))
        assertEquals(24, g.recycleValue(g.makeWeapon("pulse", 2)))
        assertEquals(40, g.recycleValue(g.makeWeapon("pulse", 3)))
        assertEquals(11, g.recycleValue(g.makeWeapon("axe", 0)))
        p.weapons.clear()
        p.weapons.add(g.makeWeapon("axe", 0))
        p.weapons.add(g.makeWeapon("pulse", 0))
        p.coins = 0.0
        val before = 11
        assertTrue(g.recycleWeapon(0))
        assertEquals(1, p.weapons.size)
        assertEquals(before.toDouble(), p.coins, 1e-9)
        assertTrue(ev.lastToast().contains("回收 重力战斧 Ⅰ · +11 星屑"))
        assertFalse(g.recycleWeapon(0)) // last weapon can't be recycled
        assertEquals(1, p.weapons.size)
        assertTrue(ev.lastToast().contains("至少保留一把武器"))
    }

    @Test fun weaponOrderSortsByTierThenDamage() {
        val (g, _) = shopGame(10.0)
        val p = g.p!!
        p.weapons.clear()
        p.weapons.add(g.makeWeapon("blade", 0))   // 15
        p.weapons.add(g.makeWeapon("pulse", 1))   // 18 tier1
        p.weapons.add(g.makeWeapon("rail", 0))    // 44
        p.weapons.add(g.makeWeapon("axe", 0))     // 42
        p.weapons.add(g.makeWeapon("smg", 1))     // 6 tier1
        val order = g.weaponOrder()
        assertEquals(listOf("pulse", "smg", "rail", "axe", "blade"), order.map { p.weapons[it].id })
    }
}

private fun assertSame(expected: Any?, actual: Any?) {
    assertTrue("expected same instance", expected === actual)
}
