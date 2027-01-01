package com.starfall.survivor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatRulesTest {
    private fun playing(seed: Long = 101L, hero: Int = 0, diff: Int = 1): Pair<Game, TestEvents> {
        val (g, ev) = newGame(seed)
        g.startRun(hero, diff)
        return g to ev
    }

    @Test fun damageOrderCritBossArmoredExecute() {
        val (g, _) = playing()
        val p = g.p!!
        p.crit = 0.0
        val e = g.spawnEnemy("chaser", 500.0, 500.0)!!
        assertEquals(35.2, e.maxHp, 1e-9)
        g.damageEnemy(e, 10.0, noSteal = true)
        assertEquals(25.2, e.hp, 1e-9)
        assertEquals(10.0, g.run!!.damage, 1e-9)

        // crit doubles
        p.crit = 1.0
        g.damageEnemy(e, 10.0, noSteal = true)
        assertEquals(5.2, e.hp, 1e-9)
        assertEquals(30.0, g.run!!.damage, 1e-9)
        p.crit = 0.0

        // boss bonus
        val boss = g.spawnBoss("boss1")
        assertEquals(1700.0 * 1.1, boss.maxHp, 1e-9)
        p.bossDamage = 0.5
        g.damageEnemy(boss, 100.0, noSteal = true)
        assertEquals(boss.maxHp - 150.0, boss.hp, 1e-9)
        p.bossDamage = 0.0

        // armored elite takes 78%
        val arm = g.spawnEnemy("tank", 600.0, 600.0, "armored")!!
        assertEquals(160.0 * 1.1 * 1.9, arm.maxHp, 1e-9)
        g.damageEnemy(arm, 100.0, noSteal = true)
        assertEquals(arm.maxHp - 78.0, arm.hp, 1e-9)
        assertEquals(1e-9, arm.xp - 10.0, 1e-9)

        // execute threshold kills a non-boss below threshold
        val e2 = g.spawnEnemy("chaser", 700.0, 700.0)!!
        p.execute = 0.3
        e2.hp = 10.0
        val kills0 = g.run!!.kills
        g.damageEnemy(e2, 1.0, noSteal = true)
        assertTrue(e2.dead)
        assertEquals(kills0 + 1, g.run!!.kills)

        // execute never applies to bosses
        boss.hp = boss.maxHp * 0.1
        val bhp = boss.hp
        g.damageEnemy(boss, 10.0, noCrit = true, noSteal = true)
        assertEquals(bhp - 10.0, boss.hp, 1e-9)
        assertFalse(boss.dead)
    }

    @Test fun burnNoCritAndLifeStealOnWeaponHits() {
        val (g, _) = playing(102L)
        val p = g.p!!
        val e = g.spawnEnemy("tank", 500.0, 500.0)!!
        e.maxHp = 1000.0; e.hp = 1000.0
        p.crit = 1.0
        g.damageEnemy(e, 10.0, noCrit = true, noSteal = true, burn = true)
        assertEquals(990.0, e.hp, 1e-9) // burn never crits
        p.crit = 0.0
        p.lifeSteal = 1.0
        p.hp = 100.0
        g.damageEnemy(e, 5.0, weapon = true)
        assertEquals(101.0, p.hp, 1e-9) // +1 per weapon hit
        val hpBefore = p.hp
        g.damageEnemy(e, 5.0, noSteal = true)
        assertEquals(hpBefore, p.hp, 1e-9)
    }

    @Test fun meleeSectorKnocksBackOnlyEnemiesInFront() {
        val (g, _) = playing(103L)
        val p = g.p!!
        p.crit = 0.0
        val front = g.spawnEnemy("tank", p.x + 100, p.y)!!
        val back = g.spawnEnemy("tank", p.x - 100, p.y)!!
        val st = WeaponStats("spear", "量子长矛", "spear", "melee", 29.0, 0.92, 150.0, 0.0, 0.0, 1, 0, 0, 0.0, 0.8, 0.0, 35.0, false, 0, rgb("#c3d6cc"))
        val fh = front.hp; val bh = back.hp; val fx = front.x
        g.fireMelee(st, 0.0)
        assertEquals(fh - 29.0, front.hp, 1e-9)
        assertEquals(fx + 35.0, front.x, 1e-9)
        assertEquals(bh, back.hp, 1e-9)
        assertEquals(1, g.effects.count { it.kind == "arc" })
    }

    @Test fun orbitWeaponHitsWithPerEnemyCooldown() {
        val (g, _) = playing(104L)
        val p = g.p!!
        p.crit = 0.0
        p.weapons.clear()
        val w = g.makeWeapon("saw", 0)
        w.angle = 0.0
        val e = g.spawnEnemy("tank", p.x + 126, p.y)!!
        e.maxHp = 1000.0; e.hp = 1000.0
        val st = g.weaponStats(w)
        assertEquals(126.0, st.range, 1e-9)
        assertEquals(1, st.count)
        g.updateOrbitWeapon(w, st)
        assertEquals(989.0, e.hp, 1e-9)
        assertEquals(st.cooldown, e.orbitCd, 1e-9)
        g.updateOrbitWeapon(w, st)
        assertEquals(989.0, e.hp, 1e-9) // still on orbit cooldown
        e.orbitCd = 0.0
        g.updateOrbitWeapon(w, st)
        assertEquals(978.0, e.hp, 1e-9)
    }

    @Test fun teslaChainsWithDecay() {
        val (g, _) = playing(105L)
        val p = g.p!!
        p.crit = 0.0
        p.execute = 0.0
        val a = g.spawnEnemy("tank", p.x + 100, p.y)!!
        val b = g.spawnEnemy("tank", p.x + 250, p.y)!!
        val c = g.spawnEnemy("tank", p.x + 400, p.y)!!
        for (e in listOf(a, b, c)) { e.maxHp = 1000.0; e.hp = 1000.0 }
        val st = WeaponStats("tesla", "电弧线圈", "coil", "tesla", 100.0, 1.15, 450.0, 0.0, 0.0, 1, 0, 3, 0.0, 0.0, 0.0, 0.0, false, 0, rgb("#c2d4e0"))
        g.fireTesla(st, a)
        assertEquals(900.0, a.hp, 1e-9)
        assertEquals(1000.0 - 78.0, b.hp, 1e-9)
        assertEquals(1000.0 - 78.0 * 0.78, c.hp, 1e-9)
        assertEquals(1, g.beams.size)
        assertEquals(4, g.beams[0].points.size)
    }

    @Test fun projectileAppliesBurnAndPierce() {
        val (g, _) = playing(106L)
        val p = g.p!!
        p.crit = 0.0; p.weapons.clear()
        val e = g.spawnEnemy("tank", p.x + 100, p.y)!!
        e.maxHp = 1000.0; e.hp = 1000.0
        val b = Bullet(p.x + 90, p.y, 100.0, 0.0, 4.0, 50.0, 1.0, 0, 0.0, 5.0, false, rgb("#ffffff"))
        g.bullets.add(b)
        g.updateGame(0.016)
        assertTrue(g.bullets.isEmpty()) // pierce 0 -> consumed
        assertEquals(950.0, e.hp, 1e-9)
        assertEquals(2.2, e.burnTime, 1e-9)
        assertEquals(5.0, e.burnDps, 1e-9)
        // burn ticks every 0.5s for 0.5 * burnDps
        e.burnTick = 0.0
        g.updateEnemies(0.016)
        assertEquals(947.5, e.hp, 1e-9)
        assertEquals(0.5, e.burnTick, 1e-9)
    }

    @Test fun rocketExplosionSplashDamagesOthersFor70Percent() {
        val (g, _) = playing(107L)
        val p = g.p!!
        p.crit = 0.0; p.weapons.clear()
        val direct = g.spawnEnemy("tank", p.x + 100, p.y)!!
        val other = g.spawnEnemy("tank", p.x + 130, p.y)!!
        for (e in listOf(direct, other)) { e.maxHp = 1000.0; e.hp = 1000.0 }
        val b = Bullet(p.x + 70, p.y, 100.0, 0.0, 8.0, 34.0, 1.0, 0, 100.0, 0.0, false, rgb("#dfb39e"))
        g.bullets.add(b)
        g.updateGame(0.016)
        assertTrue(direct.dead.not())
        assertEquals(1000.0 - 34.0, direct.hp, 1e-9)
        assertEquals(1000.0 - 34.0 * 0.7, other.hp, 1e-9)
        assertTrue(g.effects.any { it.kind == "ring" })
    }

    @Test fun splitterSpawnsTwoWeakenedSwarmOnDeath() {
        val (g, _) = playing(108L)
        val p = g.p!!
        p.crit = 0.0
        val sab = g.spawnEnemy("splitter", 500.0, 500.0)!!
        g.damageEnemy(sab, 99999.0, noCrit = true, noSteal = true)
        assertTrue(sab.dead)
        val swarms = g.enemies.filter { it.kind == "swarm" }
        assertEquals(2, swarms.size)
        val expectHp = 16.0 * 1.1 * 0.7
        for (s in swarms) {
            assertEquals(expectHp, s.hp, 1e-9)
            assertEquals(expectHp, s.maxHp, 1e-9)
        }
    }

    @Test fun bomberExplodesWithoutKillOrDrops() {
        val (g, _) = playing(109L)
        val p = g.p!!
        val kills0 = g.run!!.kills
        val drops0 = g.drops.size
        val b = g.spawnEnemy("bomber", p.x + 60, p.y)!!
        b.mode = "boomTell"; b.modeTime = 0.01
        p.invuln = 0.0; p.dodge = 0.0; p.shield = 0.0; p.god = false
        val hp0 = p.hp
        val taken0 = g.run!!.taken
        // updateEnemies iterates backwards; only bomber present
        g.updateEnemies(0.05)
        assertTrue(b.dead)
        assertEquals(kills0, g.run!!.kills)
        assertEquals(drops0, g.drops.size)
        assertTrue(g.run!!.taken > taken0)
        assertTrue(p.hp < hp0)
    }

    @Test fun playerDamageOrderDodgeShieldArmorMinAndDeath() {
        val (g, ev) = playing(110L)
        val p = g.p!!
        p.maxHp = 200.0; p.hp = 200.0
        p.shieldMax = 2.0; p.shield = 0.0
        p.armor = 0.0; p.damageTaken = 0.0; p.dodge = 0.0; p.invuln = 0.0; p.god = false

        // 1) dodge
        p.dodge = 1.0
        g.hurtPlayer(30.0)
        assertEquals(200.0, p.hp, 1e-9)
        assertEquals(0.25, p.invuln, 1e-9)
        // invulnerability window blocks the next hit
        p.dodge = 0.0; p.shield = 2.0
        g.hurtPlayer(30.0)
        assertEquals(200.0, p.hp, 1e-9)
        assertEquals(2.0, p.shield, 1e-9)
        // 2) shield layer consumed with 0.45s invulnerability
        p.invuln = 0.0
        g.hurtPlayer(30.0)
        assertEquals(1.0, p.shield, 1e-9)
        assertEquals(200.0, p.hp, 1e-9)
        assertEquals(0.45, p.invuln, 1e-9)
        assertTrue(ev.lastToast().contains("护盾抵挡了一次伤害"))
        assertEquals(0.0, g.run!!.taken, 1e-9)

        // 3) armor >= 0: 100/(100+armor*7)
        p.shield = 0.0; p.invuln = 0.0; p.armor = 100.0
        val vibes0 = ev.vibes
        g.hurtPlayer(20.0)
        assertEquals(200.0 - 2.5, p.hp, 1e-9)
        assertEquals(2.5, g.run!!.taken, 1e-9)
        assertEquals(0.5, p.invuln, 1e-9)
        assertEquals(vibes0 + 1, ev.vibes)
        assertTrue(g.shake > 0.0)

        // negative armor + damage taken multiplier
        p.invuln = 0.0; p.armor = -10.0; p.damageTaken = 0.5
        g.hurtPlayer(10.0)
        assertEquals(200.0 - 2.5 - 24.0, p.hp, 1e-9)
        assertEquals(26.5, g.run!!.taken, 1e-9)

        // minimum 1 damage
        p.invuln = 0.0; p.armor = 1000.0; p.damageTaken = 0.0
        val hpBefore = p.hp
        g.hurtPlayer(0.01)
        assertEquals(hpBefore - 1.0, p.hp, 1e-9)

        // death -> defeat result
        p.invuln = 0.0; p.armor = 0.0; p.hp = 1.0
        g.hurtPlayer(5.0)
        assertEquals(0.0, p.hp, 1e-9)
        assertEquals(Screen.RESULT, g.state)
        assertFalse(g.resultWin)
    }

    @Test fun pausedOrDeadStateIgnoresHurt() {
        val (g, _) = playing(111L)
        val p = g.p!!
        p.god = false; p.invuln = 0.0; p.dodge = 0.0; p.shield = 0.0
        val hp0 = p.hp
        g.pauseGame()
        g.hurtPlayer(10.0)
        assertEquals(hp0, p.hp, 1e-9)
        g.resumeGame()
        p.god = true
        g.hurtPlayer(10.0)
        assertEquals(hp0, p.hp, 1e-9)
    }

    @Test fun dropsCollectAndCaps() {
        val (g, ev) = playing(112L)
        val p = g.p!!
        p.coins = 0.0; p.xp = 0.0; p.level = 1; p.nextXp = 14; p.xpGain = 0.0
        g.collectDrop(Drop("shard", p.x, p.y, 4.0))
        assertEquals(4.0, p.coins, 1e-9)
        assertEquals(4.0, p.xp, 1e-9)
        p.xpGain = 1.0
        g.collectDrop(Drop("shard", p.x, p.y, 3.0))
        assertEquals(7.0, p.coins, 1e-9)
        assertEquals(10.0, p.xp, 1e-9)

        p.hp = 50.0
        g.collectDrop(Drop("heal", p.x, p.y, 20.0))
        assertEquals(70.0, p.hp, 1e-9)
        p.hp = p.maxHp - 5.0
        g.collectDrop(Drop("heal", p.x, p.y, 20.0))
        assertEquals(p.maxHp, p.hp, 1e-9)

        val count0 = p.items.values.sum()
        g.collectDrop(Drop("chest", p.x, p.y, 1.0))
        assertEquals(count0 + 1, p.items.values.sum())
        assertTrue(ev.lastToast().contains("宝箱："))

        // drop cap 400: extra shards merge into an existing shard
        val (g2, _) = newGame(113L)
        g2.startRun(0, 1)
        repeat(400) { g2.spawnDrop("shard", 100.0 + (it % 50), 100.0, 1.0) }
        assertEquals(400, g2.drops.size)
        g2.spawnDrop("shard", 500.0, 500.0, 3.0)
        assertEquals(400, g2.drops.size)
        assertEquals(4.0, g2.drops.first().value, 1e-9)
        g2.spawnDrop("heal", 500.0, 500.0, 20.0)
        assertEquals(400, g2.drops.size)
    }
}

class WaveAndBossTest {
    @Test fun enemyTableAndSpawnScaling() {
        val (g, _) = newGame(201L)
        g.startRun(0, 1)
        val ch = g.spawnEnemy("chaser", 300.0, 300.0)!!
        assertEquals(32.0 * 1.1, ch.maxHp, 1e-9)
        assertEquals(88.0 * (1 + 0.009), ch.speed, 1e-9)
        assertEquals(9.0 * 0.95 * 1.04, ch.damage, 1e-9)
        val fr = g.spawnEnemy("swarm", 300.0, 300.0, "frenzied")!!
        assertEquals(16.0 * 1.1 * 1.35, fr.maxHp, 1e-9)
        assertEquals(135.0 * 1.009 * 1.35, fr.speed, 1e-9)
        assertEquals(2.0, fr.xp, 1e-9)
        assertEquals(11.0 * 1.12, fr.r, 1e-9)
        assertEquals(listOf("chaser", "swarm"), g.availableEnemies(1))
        assertEquals(listOf("chaser", "swarm", "shooter"), g.availableEnemies(2))
        assertEquals(listOf("chaser", "swarm", "shooter", "charger"), g.availableEnemies(3))
        assertEquals(listOf("chaser", "swarm", "shooter", "charger", "tank"), g.availableEnemies(4))
        assertEquals(10, g.availableEnemies(9).size)
        assertEquals(10, g.availableEnemies(50).size)
        assertEquals(listOf("chaser", "swarm", "shooter", "charger", "tank", "splitter", "bomber", "support", "sniper", "orbiter"), g.availableEnemies(9))
        // enemy stats match the spec table
        assertEquals(31.0, Data.enemy("tank").r, 1e-9)
        assertEquals(160.0, Data.enemy("tank").hp, 1e-9)
        assertEquals(48.0, Data.enemy("tank").speed, 1e-9)
        assertEquals(18.0, Data.enemy("tank").damage, 1e-9)
        assertEquals(5.0, Data.enemy("tank").xp, 1e-9)
        assertEquals("boss2", Data.ENEMY_SPRITE["boss2"])
        assertEquals("special", Data.ENEMY_SPRITE["charger"])
        assertEquals("shooter", Data.ENEMY_SPRITE["orbiter"])
    }

    @Test fun bossSpawnStatsAndEnrage() {
        val (g, ev) = newGame(202L)
        g.startRun(0, 1)
        g.startWave(10)
        assertEquals(65.0, g.run!!.waveDuration, 1e-9)
        g.updateGame(0.016)
        val b = g.boss
        assertNotNull(b)
        assertEquals("boss1", b!!.kind)
        assertEquals(1700.0 * 1.1, b.maxHp, 1e-9)
        assertEquals(66.0, b.speed, 1e-9)
        assertEquals(20.0 * 0.95, b.damage, 1e-9)
        assertEquals(45.0, b.xp, 1e-9)
        assertEquals(62.0, b.r, 1e-9)
        assertTrue(g.run!!.bossSpawned)

        // timer running out does not end a boss wave: boss enrages instead
        g.run!!.waveTime = 0.0
        g.updateGame(0.016)
        assertTrue(g.run!!.enrage)
        assertEquals(Screen.PLAYING, g.state)
        assertFalse(b.dead)
        assertEquals(0.0, g.run!!.waveTime, 1e-9)
        // timer on normal waves requests wave end
        g.startWave(9)
        assertEquals(27.4, g.run!!.waveDuration, 1e-9)
        g.run!!.waveTime = 0.0
        g.updateGame(0.016)
        assertNotEquals(Screen.PLAYING, g.state)
    }

    @Test fun bossAndMiniWaveSkipRules() {
        // --- normal wave: skip ends wave immediately and grants bonus + interest ---
        val (g, ev) = newGame(203L)
        g.startRun(0, 1)
        val p = g.p!!
        p.harvesting = 10.0; p.economy = 0.5; p.interest = 0.1; p.coins = 100.0; p.hp = 50.0
        g.spawnEnemy("chaser", 300.0, 300.0)
        ev.clearToasts()
        g.requestSkipShop()
        assertEquals(Screen.PLAYING, g.state)
        assertEquals(2, g.run!!.wave)
        assertEquals(p.maxHp, p.hp, 1e-9)
        assertTrue(g.enemies.isEmpty())
        // bonus = round(10*1.5)=15 -> 115 ; interest = floor(115*0.1)=11 -> 126
        assertEquals(126.0, p.coins, 1e-9)
        assertTrue(ev.toasts.any { it.first.contains("波次补给 +15 星屑") })
        assertFalse(g.run!!.skipShopOnce)

        // --- mini boss wave can be skipped too ---
        val (g2, _) = newGame(204L)
        g2.startRun(0, 1)
        g2.startWave(5)
        g2.updateGame(0.016)
        val mini = g2.enemies.firstOrNull { it.mini }
        assertNotNull(mini)
        assertEquals("charger", mini!!.kind)
        assertEquals(82.0 * 1.52 * 1.1 * 7.5, mini.maxHp, 1e-6)
        g2.requestSkipShop()
        assertEquals(Screen.PLAYING, g2.state)
        assertEquals(6, g2.run!!.wave)

        // --- boss wave: skip request only recorded while boss alive ---
        val (g3, _) = newGame(205L)
        g3.startRun(0, 1)
        g3.startWave(10)
        g3.updateGame(0.016)
        val boss = g3.boss!!
        g3.requestSkipShop()
        assertEquals(Screen.PLAYING, g3.state)
        assertEquals(10, g3.run!!.wave)
        assertTrue(g3.run!!.skipShopOnce)
        assertTrue(g3.skipShopRecorded())
        assertTrue(boss.hp > 0.0)
        // once the boss dies the recorded skip jumps straight to wave 11 with no shop
        g3.damageEnemy(boss, 1e12, noCrit = true, noSteal = true)
        assertTrue(g3.run!!.bossDead)
        g3.updateGame(0.016)
        assertEquals(Screen.PLAYING, g3.state)
        assertEquals(11, g3.run!!.wave)
        assertFalse(g3.run!!.skipShopOnce)
        assertFalse(g3.skipShopRecorded())
        assertNull(g3.boss)

        // --- wave 20 victory takes priority over the recorded skip ---
        val (g4, _) = newGame(206L)
        g4.startRun(0, 1)
        g4.startWave(20)
        g4.updateGame(0.016)
        val b2 = g4.boss!!
        assertEquals("boss2", b2.kind)
        assertEquals(5200.0 * 1.1, b2.maxHp, 1e-9)
        assertEquals(72.0, b2.r, 1e-9)
        g4.requestSkipShop()
        assertTrue(g4.skipShopRecorded())
        g4.damageEnemy(b2, 1e12, noCrit = true, noSteal = true)
        g4.updateGame(0.016)
        assertEquals(Screen.RESULT, g4.state)
        assertTrue(g4.resultWin)
        assertTrue(g4.resultEndlessAvailable)
        assertFalse(g4.run!!.endless)
    }

    @Test fun miniBossCycleUsesWaveOverFiveModThree() {
        val expected = mapOf(5 to "charger", 15 to "tank", 25 to "splitter", 35 to "charger", 45 to "tank")
        for ((wave, kind) in expected) {
            val (g, _) = newGame(300L + wave)
            g.startRun(0, 1)
            g.startWave(wave)
            g.updateGame(0.016)
            val mini = g.enemies.firstOrNull { it.mini }
            assertNotNull("no mini boss at wave $wave", mini)
            assertEquals("wave $wave mini kind", kind, mini!!.kind)
            assertEquals("wave $wave touch cd", 1.5 - 0.016, mini.touchCd, 1e-6)
        }
    }

    @Test fun endlessBossScalesFromWaveTwenty() {
        val (g, _) = newGame(207L)
        g.startRun(0, 1)
        g.startWave(30)
        g.updateGame(0.016)
        val b = g.boss!!
        assertEquals("boss1", b.kind)
        assertEquals(1700.0 * 1.1 * Math.pow(1.18, 10.0), b.maxHp, 1e-6)
        assertEquals(20.0 * 0.95 * Math.pow(1.1, 10.0), b.damage, 1e-6)
    }

    @Test fun spawnBatchAndEliteRules() {
        val (g, _) = newGame(208L)
        g.startRun(0, 1)
        g.run!!.wave = 12
        g.p!!.crit = 0.0
        // first batch arrives after ~0.65s
        g.updateGame(0.01)
        val early = g.enemies.size
        var guard = 0
        while (g.enemies.size == early && guard < 200) { g.updateGame(0.01); guard++ }
        assertTrue(g.enemies.isNotEmpty())
        // batch size at wave 12 = min(4, 1+1)=2 (+1 with 30% chance)
        assertTrue(g.enemies.size in 2..3)
        // elite chance only from wave 6
        val (g2, _) = newGame(209L)
        g2.startRun(0, 1)
        repeat(40) { g2.spawnEnemy("chaser", 500.0 + it * 5, 500.0, if (it % 2 == 0) "frenzied" else "armored") }
        val fr = g2.enemies.first { it.elite == "frenzied" }
        val ar = g2.enemies.first { it.elite == "armored" }
        assertEquals(1.35, fr.maxHp / (32.0 * 1.1), 1e-9)
        assertEquals(1.9, ar.maxHp / (32.0 * 1.1), 1e-9)
    }

    @Test fun skipControlsIgnoredOutsideBattle() {
        val (g, _) = newGame(210L)
        g.startRun(0, 1)
        g.pauseGame()
        g.requestSkipShop()
        assertFalse(g.run!!.skipShopOnce)
        g.toggleSkipLevelUp()
        assertFalse(g.run!!.skipLevelUp)
        g.resumeGame()
        g.toggleSkipLevelUp()
        assertTrue(g.run!!.skipLevelUp)
        g.pauseGame()
        g.toggleSkipLevelUp()
        assertTrue(g.run!!.skipLevelUp)
    }

    private fun assertNotEquals(unexpected: Any?, actual: Any?) {
        assertTrue("expected different from $unexpected", unexpected != actual)
    }
}

class ResultAndStatsTest {
    @Test fun bestRecordRules() {
        val (g, ev) = newGame(401L)
        g.startRun(0, 1)
        g.run!!.wave = 5; g.run!!.kills = 12; g.run!!.time = 40.5
        g.showResult(false)
        assertEquals(Screen.RESULT, g.state)
        assertFalse(g.resultWin)
        assertTrue(g.resultNewBest)
        assertFalse(g.resultEndlessAvailable)
        assertEquals(5, g.best.wave)
        assertEquals(12, g.best.kills)
        assertEquals(40.5, g.best.time, 1e-9)
        assertFalse(g.best.win)
        assertEquals(1, ev.bestSaves)

        // worse run does not overwrite the record
        val saves = ev.bestSaves
        g.startRun(0, 1)
        g.run!!.wave = 3; g.run!!.kills = 50; g.run!!.time = 99.0
        g.showResult(false)
        assertFalse(g.resultNewBest)
        assertEquals(5, g.best.wave)
        assertEquals(12, g.best.kills)
        assertEquals(saves, ev.bestSaves)

        // "first clear" updates even when best wave is already 20 without a win
        g.best = BestRecord(20, 30, 100.0, false)
        g.startRun(0, 1)
        g.run!!.wave = 20; g.run!!.kills = 31; g.run!!.time = 120.0
        g.showResult(true)
        assertTrue(g.resultNewBest)
        assertTrue(g.best.win)
        assertEquals(31, g.best.kills)
        assertTrue(g.resultEndlessAvailable)
        assertEquals(saves + 1, ev.bestSaves)

        // same wave 20 without a win no longer sets a record
        g.startRun(0, 1)
        g.run!!.wave = 20; g.run!!.kills = 35
        g.showResult(false)
        assertFalse(g.resultNewBest)
        assertTrue(g.best.win)
        assertEquals(31, g.best.kills)
    }

    @Test fun continueEndlessKeepsBuildAndWinMark() {
        val (g, _) = newGame(402L)
        g.startRun(0, 1)
        g.p!!.coins = 42.0
        g.p!!.level = 9
        g.p!!.maxHp = 160.0; g.p!!.hp = 20.0
        g.p!!.weapons.add(g.makeWeapon("rail", 2))
        g.run!!.wave = 20; g.run!!.kills = 60; g.run!!.time = 200.0
        g.showResult(true)
        assertEquals(Screen.RESULT, g.state)
        assertTrue(g.resultEndlessAvailable)

        val weaponsRef = g.p!!.weapons
        val pRef = g.p
        g.continueEndless()
        assertEquals(Screen.PLAYING, g.state)
        assertTrue(g.run!!.endless)
        assertEquals(21, g.run!!.wave)
        assertSame(pRef, g.p)
        assertSame(weaponsRef, g.p!!.weapons)
        assertEquals(9, g.p!!.level)
        assertEquals(42.0, g.p!!.coins, 1e-9)
        assertEquals(2, g.p!!.weapons.size)

        // dying deep in endless refreshes the wave record but keeps the "已通关" mark
        g.run!!.wave = 24; g.run!!.kills = 99; g.run!!.time = 260.0
        g.showResult(false)
        assertTrue(g.resultNewBest)
        assertEquals(24, g.best.wave)
        assertTrue(g.best.win)
        assertEquals(99, g.best.kills)
        assertEquals(260.0, g.best.time, 1e-9)
        assertFalse(g.resultEndlessAvailable)

        // clearing standard again at wave 20 is not a new record anymore
        g.startRun(0, 1)
        g.run!!.wave = 20; g.run!!.kills = 77
        g.showResult(true)
        assertFalse(g.resultNewBest)
        assertEquals(24, g.best.wave)
        assertEquals(99, g.best.kills)
        assertTrue(g.resultEndlessAvailable)
    }

    @Test fun statRowsLayoutColorsAndCaps() {
        val (g, _) = newGame(403L)
        g.startRun(0, 1)
        val p = g.p!!
        var rows = g.statRows()
        assertEquals(23, rows.size)
        assertEquals(6, rows.count { it.group == "生存" })
        assertEquals(11, rows.count { it.group == "输出" })
        assertEquals(6, rows.count { it.group == "收益" })
        val hp = rows.first { it.label == "最大生命" }
        assertEquals("125", hp.value)
        assertEquals(1, hp.level)
        assertEquals("", hp.suffix)
        val luck0 = rows.first { it.label == "幸运" }
        assertEquals("0%", luck0.value); assertEquals(0, luck0.level); assertFalse(luck0.capped)
        val pen = rows.first { it.label == "穿透" }
        assertEquals("0", pen.value); assertEquals(0, pen.level)

        p.regen = 1.25
        rows = g.statRows()
        val hp2 = rows.first { it.label == "最大生命" }
        assertEquals(" +1.25/秒恢复", hp2.suffix)

        g.applyMods(p, modsOf("crit" to 0.8, "luck" to 75.0, "execute" to 0.3, "lifeSteal" to 0.5, "dodge" to 0.6))
        rows = g.statRows()
        for (label in listOf("暴击率", "幸运", "处决阈值", "生命偷取", "闪避")) {
            val r = rows.first { it.label == label }
            assertEquals("$label capped level", 2, r.level)
            assertTrue("$label capped flag", r.capped)
        }
        assertEquals("80%", rows.first { it.label == "暴击率" }.value)
        assertEquals("75%", rows.first { it.label == "幸运" }.value)
        assertEquals("50%", rows.first { it.label == "生命偷取" }.value)
        assertEquals("30%", rows.first { it.label == "处决阈值" }.value)
        assertEquals("60%", rows.first { it.label == "闪避" }.value)

        // negative values show as green level -1
        p.armor = -3.0
        rows = g.statRows()
        val ar = rows.first { it.label == "护甲" }
        assertEquals("-3", ar.value); assertEquals(-1, ar.level)
        // movement speed row shows merged speed with percent suffix
        g.applyMods(p, modsOf("speedPct" to -0.12))
        rows = g.statRows()
        val sp = rows.first { it.label == "移动速度" }
        assertEquals("207", sp.value)
        assertEquals(" -12%", sp.suffix)
        assertEquals(1, sp.level)
        // positive / negative percent rows
        g.applyMods(p, modsOf("damagePct" to 0.25, "damageTaken" to -0.1))
        rows = g.statRows()
        assertEquals(1, rows.first { it.label == "伤害" }.level)
        val taken = rows.first { it.label == "承受伤害" }
        assertEquals("-10%", taken.value)
        assertEquals(-1, taken.level)
        assertTrue(rows.first { it.label == "伤害" }.value.startsWith("+25%"))
    }

    @Test fun applyModsClampsAndHealthRules() {
        val (g, _) = newGame(404L)
        g.startRun(0, 1)
        val p = g.p!!
        p.hp = 50.0
        g.applyMods(p, modsOf("maxHp" to 30.0))
        assertEquals(155.0, p.maxHp, 1e-9)
        assertEquals(80.0, p.hp, 1e-9) // gains current hp with max hp increase
        g.applyMods(p, modsOf("maxHp" to -2000.0))
        assertEquals(20.0, p.maxHp, 1e-9)
        assertEquals(20.0, p.hp, 1e-9)
        g.applyMods(p, modsOf("dodge" to 5.0, "crit" to 5.0, "lifeSteal" to 5.0, "execute" to 5.0, "luck" to 500.0, "speedPct" to -5.0, "attackSpeed" to -5.0, "rangePct" to -5.0))
        assertEquals(0.6, p.dodge, 1e-9)
        assertEquals(0.8, p.crit, 1e-9)
        assertEquals(0.5, p.lifeSteal, 1e-9)
        assertEquals(0.3, p.execute, 1e-9)
        assertEquals(75.0, p.luck, 1e-9)
        assertEquals(-0.5, p.speedPct, 1e-9)
        assertEquals(-0.5, p.attackSpeed, 1e-9)
        assertEquals(-0.5, p.rangePct, 1e-9)
    }

    @Test fun clearRunResetsEverything() {
        val (g, _) = newGame(405L)
        g.startRun(0, 1)
        g.spawnEnemy("chaser", 100.0, 100.0)
        g.gainXp(100.0)
        g.showMenu()
        assertEquals(Screen.MENU, g.state)
        assertNull(g.run); assertNull(g.p); assertNull(g.shop)
        assertTrue(g.enemies.isEmpty() && g.drops.isEmpty() && g.bullets.isEmpty())
        assertTrue(g.best.wave >= 0) // persistent record survives
    }
}
