package com.starfall.survivor.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

interface GameEvents {
    fun tone(freq: Double, dur: Double, type: String = "sine", vol: Double = 0.08, slide: Double = 0.0, channel: String = "fx")
    fun toast(msg: String, bad: Boolean = false)
    fun vibrate(ms: Long)
    fun stateChanged()
    fun saveSettings()
    fun saveBest()
}

class Game(val events: GameEvents, seed: Long = System.nanoTime()) {
    val rng = Rng(seed)

    var state: Screen = Screen.MENU
        private set

    var run: Run? = null
    var p: Player? = null
    var boss: Enemy? = null
    var enemies: MutableList<Enemy> = mutableListOf()
    var bullets: MutableList<Bullet> = mutableListOf()
    var enemyBullets: MutableList<EnemyBullet> = mutableListOf()
    var drops: MutableList<Drop> = mutableListOf()
    var particles: MutableList<Particle> = mutableListOf()
    var texts: MutableList<FloatText> = mutableListOf()
    var effects: MutableList<Effect> = mutableListOf()
    var beams: MutableList<Beam> = mutableListOf()
    var shop: ShopState? = null
    var upgradeChoices: List<Upgrade> = emptyList()
    var returnState: String = "playing"
    var gain: GainInfo? = null

    var settings = Settings()
    var best = BestRecord()
    var selectedHero = 0
    var selectedDiff = 1

    // result snapshot
    var resultWin = false
    var resultNewBest = false
    var resultEndlessAvailable = false

    // input from UI (unit joystick vector)
    var moveX = 0.0
    var moveY = 0.0

    // runtime flags
    var lowFx = false
    var reduceMotion = false
    var shake = 0.0
    var hitStop = 0.0
    var clockMs = 0L
    private var hitAt = 0L
    private var statCacheKey = ""

    val TAU = Math.PI * 2

    fun clamp(v: Double, a: Double, b: Double): Double = max(a, min(b, v))
    fun lerp(a: Double, b: Double, t: Double): Double = a + (b - a) * t
    fun dist(ax: Double, ay: Double, bx: Double, by: Double): Double = hypot(ax - bx, ay - by)
    fun angleDiff(a: Double, b: Double): Double = atan2(sin(a - b), cos(a - b))

    fun applyFx() {
        lowFx = settings.fx == "low"
    }

    val isHighFx: Boolean get() = settings.fx != "low"
    val isMidFx: Boolean get() = settings.fx == "mid"

    // ===================== player & mods =====================
    fun makeWeapon(id: String, tier: Int = 0): Weapon =
        Weapon(id, tier, rng.rand(0.3), rng.rand(TAU))

    fun makePlayer(heroId: String): Player {
        val hero = Data.HEROES.firstOrNull { it.id == heroId } ?: Data.HEROES[0]
        val p = Player(hero.id)
        p.weapons.add(makeWeapon(hero.weapon))
        applyMods(p, hero.mods)
        p.hp = p.maxHp
        return p
    }

    fun applyMods(p: Player, mods: Map<String, Double>) {
        for ((k, v0) in mods) {
            when (k) {
                "maxHp" -> {
                    p.maxHp = max(20.0, p.maxHp + v0)
                    if (v0 > 0) p.hp = min(p.maxHp, p.hp + v0)
                }
                "shield" -> p.shieldMax += v0
                "speedPct" -> p.speedPct += v0
                "damagePct" -> p.damagePct += v0
                "attackSpeed" -> p.attackSpeed += v0
                "rangePct" -> p.rangePct += v0
                "armor" -> p.armor += v0
                "dodge" -> p.dodge += v0
                "crit" -> p.crit += v0
                "regen" -> p.regen += v0
                "lifeSteal" -> p.lifeSteal += v0
                "luck" -> p.luck += v0
                "pickupPct" -> p.pickupPct += v0
                "xpGain" -> p.xpGain += v0
                "economy" -> p.economy += v0
                "harvesting" -> p.harvesting += v0
                "extraProjectiles" -> p.extraProjectiles += v0
                "pierce" -> p.pierce += v0
                "chain" -> p.chain += v0
                "orbit" -> p.orbit += v0
                "bossDamage" -> p.bossDamage += v0
                "execute" -> p.execute += v0
                "interest" -> p.interest += v0
                "damageTaken" -> p.damageTaken += v0
            }
        }
        p.hp = min(p.hp, p.maxHp)
        p.dodge = clamp(p.dodge, 0.0, 0.6)
        p.crit = clamp(p.crit, 0.0, 0.8)
        p.lifeSteal = clamp(p.lifeSteal, 0.0, 0.5)
        p.luck = clamp(p.luck, 0.0, 75.0)
        p.speedPct = max(-0.5, p.speedPct)
        p.attackSpeed = max(-0.5, p.attackSpeed)
        p.rangePct = max(-0.5, p.rangePct)
        p.execute = clamp(p.execute, 0.0, 0.3)
        bumpStats()
    }

    fun bumpStats() { statCacheKey = "" }

    // ===================== state transitions =====================
    private fun setState(s: Screen) {
        state = s
        events.stateChanged()
    }

    fun showSelect() = setState(Screen.SELECT)
    fun showMenu() { run = null; p = null; shop = null; clearEntities(); setState(Screen.MENU) }

    fun startRun(heroIdx: Int = selectedHero, diffIdx: Int = selectedDiff) {
        selectedHero = heroIdx
        selectedDiff = diffIdx
        run = Run(difficulty = diffIdx)
        p = makePlayer(Data.HEROES[heroIdx].id)
        bumpStats()
        shop = null
        boss = null
        clearEntities()
        startWave(1)
        events.tone(330.0, 0.18, "sawtooth", 0.08, 330.0)
    }

    fun clearEntities() {
        enemies.clear(); bullets.clear(); enemyBullets.clear(); drops.clear()
        particles.clear(); texts.clear(); effects.clear(); beams.clear()
    }

    private fun setPaletteHint(n: Int) { /* visual palettes are handled by renderer if desired */ }

    fun isBossWave(n: Int) = n % 10 == 0
    fun isMiniWave(n: Int) = n % 5 == 0 && !isBossWave(n)
    fun waveHpScale(n: Int): Double = if (n <= 20) 1 + (n - 1) * 0.13 else (1 + 19 * 0.13) * 1.18.pow(n - 20)
    fun waveDamageScale(n: Int): Double = if (n <= 20) 1 + n * 0.04 else (1 + 20 * 0.04) * 1.1.pow(n - 20)
    fun waveSpawnGap(n: Int): Double =
        max(0.12, 1.05 - n * 0.028) * (if (n > 20) max(0.4, 0.96.pow(n - 20)) else 1.0)

    fun startWave(n: Int) {
        val r = run ?: return
        val p = p ?: return
        r.wave = n
        setPaletteHint(n)
        r.waveDuration = if (isBossWave(n)) 65.0 else min(22 + n * 0.6, 34.0)
        r.waveTime = r.waveDuration
        r.spawnTimer = 0.65
        r.bossSpawned = false
        r.miniSpawned = false
        r.bossDead = false
        r.endRequested = null
        r.enrage = false
        r.skipShopOnce = false
        r.rerolls = 0
        enemies.clear(); bullets.clear(); enemyBullets.clear(); effects.clear(); beams.clear()
        boss = null
        p.x = Data.WORLD_W / 2; p.y = Data.WORLD_H / 2
        p.invuln = 1.0
        p.hp = p.maxHp
        p.shield = p.shieldMax
        shop = null
        setState(Screen.PLAYING)
        val left = drops.size
        val head = when {
            isBossWave(n) -> if (n % 20 == 0) "终极 Boss 波次 $n：击败虚空母体！" else "大 Boss 波次 $n：击败星骸督军！"
            isMiniWave(n) -> "第 $n 波 · 小型首领出没 · 坚持 ${r.waveDuration.roundToInt()} 秒"
            else -> "第 $n 波 · 坚持 ${r.waveDuration.roundToInt()} 秒"
        }
        events.toast(head + if (left > 0) " · 场上遗留 $left 个掉落" else "")
        events.tone(220.0, 0.15, "square", 0.07, 180.0)
    }

    fun pauseGame() {
        if (state != Screen.PLAYING) return
        setState(Screen.PAUSED)
        events.tone(180.0, 0.08, "sine", 0.06)
    }

    fun resumeGame() {
        if (state != Screen.PAUSED) return
        setState(Screen.PLAYING)
        events.tone(320.0, 0.08, "sine", 0.06)
    }

    fun endWave() {
        val r = run ?: return
        val p = p ?: return
        if (state == Screen.RESULT) return
        p.hp = p.maxHp
        enemies.clear(); enemyBullets.clear(); bullets.clear()
        val bonus = ((p.harvesting) * (1 + p.economy)).roundToLong().toDouble()
        if (bonus != 0.0) {
            p.coins += bonus
            events.toast("波次补给 +${bonus.toLong()} 星屑")
        }
        if (p.interest > 0 && p.coins > 0) {
            val interest = min(50.0, floor(p.coins * p.interest))
            p.coins += interest
        }
        r.endRequested = null
        val skipShop = r.skipShopOnce
        r.skipShopOnce = false
        if (r.wave == 20 && !r.endless) {
            if (p.pendingLevels > 0 && !r.skipLevelUp) showLevelUp("victory") else showResult(true)
            return
        }
        if (skipShop) {
            startWave(r.wave + 1)
            return
        }
        if (p.pendingLevels > 0 && !r.skipLevelUp) showLevelUp("shop") else openShop()
    }

    fun cancelSkipShopFlag() { run?.skipShopOnce = false }

    /** Long-press "skip shop" in battle. Returns true when the wave was ended immediately. */
    fun requestSkipShop() {
        val r = run ?: return
        if (state != Screen.PLAYING) return
        if (isBossWave(r.wave) && !r.bossDead) {
            // Boss wave: only record the request, cannot end the wave early.
            r.skipShopOnce = true
            events.toast(if (r.bossSpawned) "已记录：打完后跳过商店" else "已记录：打完后跳过商店")
            events.tone(520.0, 0.08, "sine", 0.06, 120.0)
            return
        }
        r.skipShopOnce = true
        events.tone(520.0, 0.1, "sine", 0.07, 160.0)
        endWave()
    }

    fun skipShopRecorded(): Boolean {
        val r = run ?: return false
        return r.skipShopOnce && isBossWave(r.wave) && !r.bossDead
    }

    /** Toggle skip-levelup. Turning it off with pending levels opens the upgrade screen immediately. */
    fun toggleSkipLevelUp() {
        val r = run ?: return
        if (state != Screen.PLAYING) return
        r.skipLevelUp = !r.skipLevelUp
        events.tone(if (r.skipLevelUp) 520.0 else 340.0, 0.1, "sine", 0.07, 120.0)
        events.toast(if (r.skipLevelUp) "已开启跳过升级 · 次数保留" else "已关闭跳过升级")
        if (!r.skipLevelUp) {
            val p = p
            if (p != null && p.pendingLevels > 0) showLevelUp("playing")
        }
    }

    fun showResult(win: Boolean) {
        val r = run ?: return
        val p = p ?: return
        resultWin = win
        resultEndlessAvailable = win && !r.endless
        var newBest = false
        if (r.wave > best.wave || (win && !best.win)) {
            // Once the standard mode has been cleared, an endless run that ends later keeps the "已通关" mark.
            val keepWin = win || (best.win && r.wave > 20)
            best = BestRecord(r.wave, r.kills, r.time, keepWin)
            newBest = true
            events.saveBest()
        }
        resultNewBest = newBest
        setState(Screen.RESULT)
        events.tone(if (win) 660.0 else 110.0, 0.5, if (win) "sine" else "sawtooth", 0.1, if (win) 440.0 else -50.0)
    }

    fun continueEndless() {
        val r = run ?: return
        r.endless = true
        startWave(21)
    }

    // ===================== upgrades =====================
    fun rollRarity(luck: Double = 0.0): Int {
        val x = rng.next() * 100 - luck * 0.08
        return if (x < 2) 3 else if (x < 14) 2 else if (x < 43) 1 else 0
    }

    fun gainXp(v: Double) {
        val p = p ?: return
        p.xp += v * (1 + p.xpGain)
        while (p.xp >= p.nextXp) {
            p.xp -= p.nextXp
            p.level++
            p.pendingLevels++
            p.nextXp = floor(10 + p.level * 5 + 1.5 * p.level.toDouble().pow(1.35)).toInt()
            effects.add(Effect("ring", p.x, p.y, 8.0, 96.0, 0.5, 0.5, rgb("#c3d6cc")))
        }
    }

    fun showLevelUp(returnState: String = "playing") {
        this.returnState = returnState
        rollUpgrades()
        setState(Screen.LEVELUP)
        events.tone(520.0, 0.18, "sine", 0.08, 360.0)
    }

    fun rollUpgrades() {
        val p = p ?: return
        var pool = Data.UPGRADES.filter { !allCapped(it.mods) }
        if (pool.isEmpty()) pool = Data.UPGRADES
        val choices = ArrayList<Upgrade>()
        while (choices.size < 3 && pool.isNotEmpty()) {
            val rarity = rollRarity(p.luck * 0.35)
            val cands = pool.filter { it.rarity == rarity && it !in choices }
            val rest = pool.filter { it !in choices }
            val c = if (cands.isNotEmpty()) rng.pick(cands) else if (rest.isNotEmpty()) rng.pick(rest) else null
            if (c == null) break
            choices.add(c)
        }
        upgradeChoices = choices
    }

    /** Applies the chosen upgrade immediately. The UI shows a "已获得" overlay then calls afterGain(). */
    fun chooseUpgrade(i: Int) {
        val p = p ?: return
        if (state != Screen.LEVELUP || p.pendingLevels <= 0) return
        val u = upgradeChoices.getOrNull(i) ?: return
        applyMods(p, u.mods)
        p.pendingLevels = max(0, p.pendingLevels - 1)
        events.tone(700.0, 0.12, "sine", 0.08, 180.0)
        gain = GainInfo(u.name, u.desc, u.rarity)
    }

    fun afterGain() {
        val p = p ?: return
        gain = null
        if (p.pendingLevels > 0) {
            rollUpgrades()
        } else if (returnState == "shop") {
            openShop()
        } else if (returnState == "victory") {
            showResult(true)
        } else {
            setState(Screen.PLAYING)
        }
    }

    fun previewValueText(mods: Map<String, Double>): String {
        val p = p ?: return ""
        // For the upgrade card footer: show one primary stat's current → after value.
        val parts = ArrayList<String>()
        for ((k, v) in mods) {
            parts.add(when (k) {
                "maxHp" -> "生命 ${p.maxHp.roundToInt()} → ${(p.maxHp + v).coerceAtLeast(20.0).roundToInt()}"
                "damagePct" -> "伤害 ${pct(p.damagePct)} → ${pct(p.damagePct + v)}"
                "attackSpeed" -> "攻速 ${pct(p.attackSpeed)} → ${pct(p.attackSpeed + v)}"
                "rangePct" -> "射程 ${pct(p.rangePct)} → ${pct(p.rangePct + v)}"
                "speedPct" -> "移速 ${pct(p.speedPct)} → ${pct(p.speedPct + v)}"
                "armor" -> "护甲 ${p.armor.roundToInt()} → ${(p.armor + v).roundToInt()}"
                "dodge" -> "闪避 ${(p.dodge * 100).roundToInt()}% → ${(min(0.6, p.dodge + v) * 100).roundToInt()}%"
                "crit" -> "暴击 ${(p.crit * 100).roundToInt()}% → ${(min(0.8, p.crit + v) * 100).roundToInt()}%"
                "regen" -> "每秒回复 ${num(p.regen)} → ${num(p.regen + v)}"
                "lifeSteal" -> "吸血 ${(p.lifeSteal * 100).roundToInt()}% → ${(min(0.5, p.lifeSteal + v) * 100).roundToInt()}%"
                "luck" -> "幸运 ${p.luck.roundToInt()}% → ${min(75.0, p.luck + v).roundToInt()}%"
                "pickupPct" -> "拾取范围 ${pct(p.pickupPct)} → ${pct(p.pickupPct + v)}"
                "xpGain" -> "经验 ${pct(p.xpGain)} → ${pct(p.xpGain + v)}"
                "economy" -> "经济 ${pct(p.economy)} → ${pct(p.economy + v)}"
                "harvesting" -> "收获 ${p.harvesting.roundToInt()} → ${(p.harvesting + v).roundToInt()}"
                "extraProjectiles" -> "额外弹丸 ${p.extraProjectiles.roundToInt()} → ${(p.extraProjectiles + v).roundToInt()}"
                "pierce" -> "穿透 ${p.pierce.roundToInt()} → ${(p.pierce + v).roundToInt()}"
                "chain" -> "连锁 ${p.chain.roundToInt()} → ${(p.chain + v).roundToInt()}"
                "orbit" -> "环绕体 ${p.orbit.roundToInt()} → ${(p.orbit + v).roundToInt()}"
                "shield" -> "护盾 ${p.shieldMax.roundToInt()} → ${(p.shieldMax + v).roundToInt()}"
                "bossDamage" -> "首领伤害 ${pct(p.bossDamage)} → ${pct(p.bossDamage + v)}"
                "execute" -> "处决阈值 ${(p.execute * 100).roundToInt()}% → ${(min(0.3, p.execute + v) * 100).roundToInt()}%"
                "interest" -> "利息 ${pct(p.interest)} → ${pct(p.interest + v)}"
                "damageTaken" -> "承受伤害 ${pct(p.damageTaken)} → ${pct(p.damageTaken + v)}"
                else -> ""
            })
        }
        return parts.filter { it.isNotEmpty() }.joinToString("；")
    }

    // ===================== shop =====================
    fun makeShop() {
        shop = ShopState()
        rollShop(true)
    }

    fun itemPrice(item: Item): Int {
        val wave = run?.wave ?: 1
        return max(1, ((item.price + wave * 1.5) * (1 + item.rarity * 0.1)).roundToInt())
    }

    fun newOffer(): Offer {
        val p = p ?: throw IllegalStateException("no player")
        val wave = run?.wave ?: 1
        val weapon = rng.next() < 0.42
        val rarity = rollRarity(p.luck)
        return if (weapon) {
            val base = rng.pick(Data.WEAPONS)
            val tier = clamp(rarity.toDouble() - (if (rng.next() < 0.65) 1 else 0), 0.0, 3.0).toInt()
            val cost = ((base.price + wave * 1.8) * TIER_PRICE[tier]).roundToInt()
            Offer("weapon", base.id, tier, cost)
        } else {
            var cands = Data.ITEMS.filter { it.rarity == rarity && !allCapped(it.mods) }
            if (cands.isEmpty()) cands = Data.ITEMS.filter { it.rarity == rarity }
            if (cands.isEmpty()) cands = Data.ITEMS.filter { !allCapped(it.mods) }
            if (cands.isEmpty()) cands = Data.ITEMS
            val ref = rng.pick(cands)
            Offer("item", ref.id, 0, itemPrice(ref))
        }
    }

    fun rollShop(fresh: Boolean = false) {
        val r = run ?: return
        val p = p ?: return
        val s = shop ?: ShopState().also { shop = it }
        if (fresh) {
            val carry = (r.lockedOffers ?: emptyList()).filter { it.locked && !it.sold }
            r.lockedOffers = null
            val slots = arrayOfNulls<Offer>(4)
            for (o in carry) {
                val k = if (o.slot in 0..3 && slots[o.slot] == null) o.slot else slots.indexOf(null)
                if (k >= 0) slots[k] = Offer(o.kind, o.refId, o.tier, o.cost, o.sold, o.locked, o.slot)
            }
            for (i in 0..3) if (slots[i] == null) slots[i] = newOffer()
            if (r.wave == 1) {
                val base = rng.pick(Data.WEAPONS)
                slots[0] = Offer("weapon", base.id, 0, min(10.0, min(base.price.toDouble(), p.coins)).toInt())
            }
            s.offers = slots.toMutableList()
        } else {
            s.offers = s.offers.map { o ->
                if (o != null && o.locked && !o.sold) o else newOffer()
            }.toMutableList()
        }
        s.offers.forEachIndexed { i, o -> o?.slot = i }
        s.rerolls = 0
    }

    fun openShop() {
        if (run == null) return
        if (shop == null) makeShop()
        setState(Screen.SHOP)
    }

    fun rerollCost(): Int {
        val r = run ?: return 0
        return 2 + r.wave + (shop?.rerolls ?: 0)
    }

    fun rerollShop(): Boolean {
        if (state != Screen.SHOP) return false
        val s = shop ?: return false
        val p = p ?: return false
        val offers = s.offers
        if (offers.all { it == null || it.locked }) {
            events.toast("四个商品都已锁定，先解锁再刷新")
            return false
        }
        val cost = rerollCost()
        if (p.coins < cost) {
            events.toast("余额不足，请上转转", true)
            return false
        }
        p.coins -= cost
        s.rerolls++
        val n = s.rerolls
        rollShop(false)
        s.rerolls = n
        events.tone(300.0, 0.08, "square", 0.05, 120.0)
        return true
    }

    fun canAddWeapon(id: String, tier: Int): Boolean {
        val p = p ?: return false
        if (p.weapons.size < 6) return true
        return tier < 3 && p.weapons.any { it.id == id && it.tier == tier }
    }

    fun buyOffer(i: Int): Boolean {
        if (state != Screen.SHOP) return false
        val s = shop ?: return false
        val p = p ?: return false
        val o = s.offers.getOrNull(i) ?: return false
        if (o.sold) return false
        if (p.coins < o.cost) {
            events.toast("余额不足，请上转转", true)
            return false
        }
        if (o.kind == "weapon" && !canAddWeapon(o.refId, o.tier)) {
            events.toast("武器栏已满，且没有完全相同的同阶武器可合成", true)
            return false
        }
        p.coins -= o.cost
        o.sold = true
        if (o.kind == "item") {
            val item = Data.item(o.refId)
            applyMods(p, item.mods)
            p.items[item.id] = (p.items[item.id] ?: 0) + 1
            events.toast("获得道具：${item.name}")
        } else {
            val def = Data.weapon(o.refId)
            if (p.weapons.size >= 6) {
                val at = p.weapons.indexOfFirst { it.id == o.refId && it.tier == o.tier }
                if (at >= 0) {
                    p.weapons[at] = makeWeapon(o.refId, o.tier + 1)
                    events.toast("武器栏已满 · 自动合成 ${def.name} ${ROMAN[o.tier + 1]}")
                    events.tone(720.0, 0.2, "triangle", 0.08, 300.0)
                }
            } else {
                p.weapons.add(makeWeapon(o.refId, o.tier))
                val dup = p.weapons.count { it.id == o.refId && it.tier == o.tier } > 1
                events.toast("装备武器：${def.name} ${ROMAN[o.tier]}" + if (dup) " · 可在下方手动合成" else "")
            }
        }
        events.tone(620.0, 0.1, "sine", 0.07, 220.0)
        bumpStats()
        return true
    }

    fun canMergeAt(i: Int): Boolean {
        val p = p ?: return false
        val w = p.weapons.getOrNull(i) ?: return false
        if (w.tier >= 3) return false
        return p.weapons.any { it !== w && it.id == w.id && it.tier == w.tier }
    }

    fun mergeWeapon(i: Int): Boolean {
        if (state != Screen.SHOP) return false
        val p = p ?: return false
        val w = p.weapons.getOrNull(i) ?: return false
        if (w.tier >= 3) { events.toast("Ⅳ阶已是最高阶，无法继续合成", true); return false }
        val j = p.weapons.indexOfFirst { it !== w && it.id == w.id && it.tier == w.tier }
        if (j < 0) { events.toast("没有第二把同名同阶武器", true); return false }
        val def = Data.weapon(w.id)
        p.weapons.removeAt(j)
        val idx = p.weapons.indexOf(w)
        p.weapons[idx] = makeWeapon(w.id, w.tier + 1)
        events.toast("合成 ${def.name} ${ROMAN[w.tier + 1]}")
        events.tone(520.0 + w.tier * 140, 0.18, "triangle", 0.08, 280.0)
        bumpStats()
        return true
    }

    fun recycleValue(w: Weapon): Int {
        val d = Data.weapon(w.id)
        return max(4, (d.price * RECYCLE_MULT[w.tier]).roundToInt())
    }

    fun recycleWeapon(i: Int): Boolean {
        if (state != Screen.SHOP) return false
        val p = p ?: return false
        if (p.weapons.size <= 1) { events.toast("至少保留一把武器", true); return false }
        val w = p.weapons.getOrNull(i) ?: return false
        val value = recycleValue(w)
        val d = Data.weapon(w.id)
        p.weapons.removeAt(i)
        p.coins += value
        events.toast("回收 ${d.name} ${ROMAN[w.tier]} · +$value 星屑")
        events.tone(180.0, 0.1, "triangle", 0.06, -60.0)
        bumpStats()
        return true
    }

    fun toggleLock(i: Int) {
        if (state != Screen.SHOP) return
        val o = shop?.offers?.getOrNull(i) ?: return
        if (o.sold) return
        o.locked = !o.locked
        events.tone(if (o.locked) 560.0 else 300.0, 0.07, "sine", 0.06)
        val nm = refName(o)
        events.toast(if (o.locked) "已锁定商品：$nm" else "已解锁～")
    }

    fun refName(o: Offer): String =
        if (o.kind == "weapon") "${Data.weapon(o.refId).name} ${ROMAN[o.tier]}" else Data.item(o.refId).name

    fun nextWave() {
        if (state != Screen.SHOP) return
        val r = run ?: return
        // Use the current slot index (not the offer's stored slot) so locked items always
        // return to the position they were locked in.
        val carry = (shop?.offers ?: emptyList()).mapIndexedNotNull { i, o ->
            if (o != null && o.locked && !o.sold) Offer(o.kind, o.refId, o.tier, o.cost, o.sold, o.locked, i) else null
        }
        r.lockedOffers = if (carry.isNotEmpty()) carry else null
        startWave(r.wave + 1)
    }

    // ===================== enemies & spawning =====================
    private fun burstColor(kind: String): Int = rgb(when (kind) {
        "chaser" -> "#d5a7b1"; "swarm" -> "#e4be82"; "tank" -> "#8e77a8"; "shooter" -> "#7fa6c0"
        "charger" -> "#dfb39e"; "splitter" -> "#7ea396"; "bomber" -> "#e4be82"; "support" -> "#c3d6cc"
        "sniper" -> "#c1b3d2"; "orbiter" -> "#7ea396"; "boss1" -> "#d5a7b1"; else -> "#c1b3d2"
    })

    fun spawnEnemy(kind: String, x: Double, y: Double, elite: String? = null): Enemy? {
        val r = run ?: return null
        if (enemies.size >= 260) return null
        val d = Data.enemy(kind)
        val diff = Data.DIFFICULTIES[r.difficulty]
        val scale = waveHpScale(r.wave)
        val e = Enemy(
            kind, x, y, d.r,
            maxHp = d.hp * scale * diff.hp, hp = 0.0,
            speed = d.speed * (1 + min(0.35, r.wave * 0.009)),
            damage = d.damage * diff.damage * waveDamageScale(r.wave),
            xp = d.xp, color = burstColor(kind), elite = elite
        )
        e.hp = e.maxHp
        e.touchCd = rng.rand(0.5)
        e.shootCd = rng.rand(2.0, 0.4)
        e.specialCd = rng.rand(2.5, 1.0)
        e.angle = rng.rand(TAU)
        if (elite == "frenzied") {
            e.speed *= 1.35; e.damage *= 1.2; e.r *= 1.12; e.maxHp *= 1.35; e.hp = e.maxHp; e.xp *= 2
        } else if (elite == "armored") {
            e.maxHp *= 1.9; e.hp = e.maxHp; e.damage *= 1.15; e.r *= 1.18; e.xp *= 2
        }
        enemies.add(e)
        effects.add(Effect("ring", x, y, e.r * 0.4, e.r * 2.4, 0.5, 0.5, rgb("#d5a7b1")))
        return e
    }

    fun spawnAtEdge(kind: String, elite: String? = null): Enemy? {
        var x: Double
        var y: Double
        var tries = 0
        val p = p
        do {
            val side = (rng.next() * 4).toInt()
            when (side) {
                0 -> { x = rng.rand(Data.WORLD_W - 60, 60.0); y = 45.0 }
                1 -> { x = Data.WORLD_W - 45; y = rng.rand(Data.WORLD_H - 60, 60.0) }
                2 -> { x = rng.rand(Data.WORLD_W - 60, 60.0); y = Data.WORLD_H - 45 }
                else -> { x = 45.0; y = rng.rand(Data.WORLD_H - 60, 60.0) }
            }
            tries++
        } while (p != null && hypot(x - p.x, y - p.y) < 300 && tries < 8)
        return spawnEnemy(kind, x, y, elite)
    }

    fun availableEnemies(w: Int): List<String> {
        val a = ArrayList<String>(listOf("chaser", "swarm"))
        if (w >= 2) a.add("shooter")
        if (w >= 3) a.add("charger")
        if (w >= 4) a.add("tank")
        if (w >= 5) a.add("splitter")
        if (w >= 6) a.add("bomber")
        if (w >= 7) a.add("support")
        if (w >= 8) a.add("sniper")
        if (w >= 9) a.add("orbiter")
        return a
    }

    fun spawnBoss(which: String): Enemy {
        val r = run!!
        val wave = r.wave
        val diff = Data.DIFFICULTIES[r.difficulty]
        val second = which != "boss1"
        val endlessScale = if (wave > 20) 1.18.pow(wave - 20) else 1.0
        val endlessDmg = if (wave > 20) 1.1.pow(wave - 20) else 1.0
        val e = Enemy(
            kind = if (second) "boss2" else "boss1",
            x = Data.WORLD_W / 2, y = 100.0, r = if (second) 72.0 else 62.0,
            maxHp = (if (second) 5200.0 else 1700.0) * diff.hp * endlessScale, hp = 0.0,
            speed = if (second) 58.0 else 66.0,
            damage = (if (second) 26.0 else 20.0) * diff.damage * endlessDmg,
            xp = if (second) 100.0 else 45.0,
            color = rgb(if (second) "#c1b3d2" else "#d5a7b1")
        )
        e.boss = true
        e.hp = e.maxHp
        e.shootCd = 1.0
        e.specialCd = 3.0
        e.phase = 1
        enemies.add(e)
        r.bossSpawned = true
        boss = e
        events.toast(if (second) "终极首领 · 虚空母体降临" else "大首领 · 星骸督军降临")
        events.tone(85.0, 0.65, "sawtooth", 0.12, 50.0, "boom")
        events.tone(300.0, 0.22, "sawtooth", 0.06, -120.0, "warn")
        events.tone(210.0, 0.3, "sawtooth", 0.06, -70.0, "warn")
        return e
    }

    fun spawnMiniBoss(wave: Int): Enemy? {
        val kinds = listOf("tank", "charger", "splitter")
        val kind = kinds[(wave / 5) % kinds.size]
        val e = spawnEnemy(kind, Data.WORLD_W / 2, 130.0) ?: return null
        e.mini = true
        e.maxHp *= 7.5; e.hp = e.maxHp
        e.damage *= 1.45; e.r *= 1.45; e.speed *= 0.92; e.xp *= 8; e.touchCd = 1.5
        run?.miniSpawned = true
        events.toast("小型首领出现：${Data.enemy(kind).name}")
        events.tone(96.0, 0.4, "sawtooth", 0.1, 60.0)
        return e
    }

    fun updateSpawning(dt: Double) {
        val r = run ?: return
        val bossWave = isBossWave(r.wave)
        if (bossWave && !r.bossSpawned) spawnBoss(if (r.wave % 20 == 0) "boss2" else "boss1")
        if (isMiniWave(r.wave) && !r.miniSpawned) spawnMiniBoss(r.wave)
        r.spawnTimer -= dt
        if (r.spawnTimer <= 0) {
            val diff = Data.DIFFICULTIES[r.difficulty]
            val base = waveSpawnGap(r.wave)
            val batch = min(4, 1 + r.wave / 9) + if (r.wave >= 12 && rng.next() < 0.3) 1 else 0
            val avail = availableEnemies(r.wave)
            for (i in 0 until batch) {
                val elite = if (r.wave >= 6 && rng.next() < min(0.13, 0.025 + r.wave * 0.003))
                    (if (rng.next() < 0.5) "frenzied" else "armored") else null
                spawnAtEdge(rng.pick(avail), elite)
            }
            r.spawnTimer = base / diff.spawn * (if (bossWave) 1.65 else 1.0) * (if (r.enrage) 0.65 else 1.0)
        }
        if (!bossWave && r.waveTime <= 0) r.endRequested = "timer"
        if (bossWave && r.waveTime <= 0 && !r.enrage) {
            r.enrage = true
            r.waveTime = 0.0
            events.toast("Boss 进入狂暴状态！")
            events.tone(100.0, 0.4, "sawtooth", 0.1, 80.0)
        }
    }

    fun updateEnemies(dt: Double) {
        val p = p ?: return
        for (i in enemies.size - 1 downTo 0) {
            if (i >= enemies.size) continue
            val e = enemies[i]
            if (e.dead) continue
            e.hitFlash = max(0.0, e.hitFlash - dt)
            e.touchCd = max(0.0, e.touchCd - dt)
            e.orbitCd = max(0.0, e.orbitCd - dt)
            if (e.burnTime > 0) {
                e.burnTime -= dt
                e.burnTick -= dt
                if (e.burnTick <= 0) {
                    e.burnTick = 0.5
                    damageEnemy(e, e.burnDps * 0.5, noCrit = true, noSteal = true, burn = true)
                }
            }
            if (e.dead) continue
            if (e.boss) { updateBoss(e, dt); continue }
            val dx = p.x - e.x
            val dy = p.y - e.y
            val d = hypot(dx, dy).let { if (it == 0.0) 1.0 else it }
            val nx = dx / d
            val ny = dy / d
            e.angle = atan2(dy, dx)
            var mx = nx
            var my = ny
            var speed = e.speed
            when (e.kind) {
                "shooter", "sniper" -> {
                    val desired = if (e.kind == "sniper") 430.0 else 300.0
                    val dir = if (d < desired * 0.8) -1.0 else if (d > desired * 1.15) 1.0 else 0.0
                    mx = nx * dir; my = ny * dir
                    e.shootCd -= dt
                    if (e.shootCd <= 0 && d < 650) {
                        val diff = Data.DIFFICULTIES[run!!.difficulty]
                        enemyShot(e, if (e.kind == "sniper") 560.0 else 310.0,
                            if (e.kind == "sniper") e.damage else 8.0 * diff.damage,
                            if (e.kind == "sniper") 7.0 else 6.0)
                        e.shootCd = if (e.kind == "sniper") 2.8 else 2.1
                    }
                }
                "orbiter" -> {
                    val dir = if (d > 260) 1.0 else if (d < 180) -1.0 else 0.0
                    mx = nx * dir - ny * 0.75; my = ny * dir + nx * 0.75
                    e.shootCd -= dt
                    if (e.shootCd <= 0 && d < 520) {
                        enemyShot(e, 340.0, e.damage * 0.7, 6.0)
                        e.shootCd = 2.4
                    }
                }
                "charger" -> {
                    e.specialCd -= dt
                    if (e.mode == "move" && e.specialCd <= 0 && d < 520) {
                        e.mode = "chargeTell"; e.modeTime = 0.72; e.vx = nx; e.vy = ny; speed = 0.0
                    } else if (e.mode == "chargeTell") {
                        e.modeTime -= dt; speed = 0.0
                        if (e.modeTime <= 0) {
                            e.mode = "charge"; e.modeTime = 0.55
                            events.tone(130.0, 0.1, "sawtooth", 0.035, 80.0, "charge")
                        }
                    } else if (e.mode == "charge") {
                        e.modeTime -= dt; mx = e.vx; my = e.vy; speed = 430.0
                        if (e.modeTime <= 0) { e.mode = "move"; e.specialCd = 3.2 }
                    }
                }
                "bomber" -> {
                    if (e.mode == "move" && d < 95) {
                        e.mode = "boomTell"; e.modeTime = 0.65; speed = 0.0
                    } else if (e.mode == "boomTell") {
                        e.modeTime -= dt; speed = 0.0
                        if (e.modeTime <= 0) { explodeEnemy(e); continue }
                    }
                }
                "support" -> {
                    e.specialCd -= dt
                    if (e.specialCd <= 0) {
                        for (other in enemies) {
                            if (!other.dead && other !== e && dist(e.x, e.y, other.x, other.y) < 190) {
                                other.hp = min(other.maxHp, other.hp + other.maxHp * 0.045)
                                effects.add(Effect("heal", other.x, other.y, 0.0, 0.0, 0.45, 0.45))
                            }
                        }
                        e.specialCd = 3.5
                    }
                    if (d < 230) { mx = -nx; my = -ny }
                }
            }
            e.x = clamp(e.x + mx * speed * dt, e.r, Data.WORLD_W - e.r)
            e.y = clamp(e.y + my * speed * dt, e.r, Data.WORLD_H - e.r)
            if (d < e.r + p.r && e.touchCd <= 0) {
                hurtPlayer(e.damage)
                e.touchCd = 0.9
                e.x -= nx * 18; e.y -= ny * 18
            }
        }
    }

    fun updateBoss(e: Enemy, dt: Double) {
        val p = p ?: return
        val r = run ?: return
        val rage = if (r.enrage) 1.3 else 1.0
        val rageCd = if (r.enrage) 0.77 else 1.0
        val dx = p.x - e.x
        val dy = p.y - e.y
        val d = hypot(dx, dy).let { if (it == 0.0) 1.0 else it }
        val nx = dx / d
        val ny = dy / d
        e.phase = if (e.hp < e.maxHp * 0.5) 2 else 1
        e.specialCd -= dt
        e.shootCd -= dt
        e.angle += dt * (if (e.phase == 2) 1.2 else 0.7)
        if (e.mode == "tell") {
            e.modeTime -= dt
            if (e.modeTime <= 0) {
                e.mode = "charge"; e.modeTime = 0.75; e.vx = nx; e.vy = ny
                events.tone(90.0, 0.18, "sawtooth", 0.08, 140.0, "boss")
            }
        } else if (e.mode == "charge") {
            e.modeTime -= dt
            val sp = if (e.phase == 2) 560.0 else 450.0
            e.x = clamp(e.x + e.vx * sp * rage * dt, e.r, Data.WORLD_W - e.r)
            e.y = clamp(e.y + e.vy * sp * rage * dt, e.r, Data.WORLD_H - e.r)
            if (e.modeTime <= 0) {
                e.mode = "move"
                e.specialCd = (if (e.phase == 2) 3.2 else 4.5) * rageCd
            }
        } else {
            e.x = clamp(e.x + nx * e.speed * rage * dt, e.r, Data.WORLD_W - e.r)
            e.y = clamp(e.y + ny * e.speed * rage * dt, e.r, Data.WORLD_H - e.r)
            if (e.specialCd <= 0) {
                if (rng.next() < 0.45) {
                    e.mode = "tell"; e.modeTime = 0.85
                } else {
                    bossRadial(e, if (e.kind == "boss2") 16 else 12)
                    e.specialCd = (if (e.phase == 2) 2.8 else 4.2) * rageCd
                }
            }
        }
        if (e.shootCd <= 0) {
            if (e.kind == "boss2" && e.phase == 2) {
                val pool = listOf("swarm", "chaser", "shooter")
                repeat(3) { spawnAtEdge(rng.pick(pool)) }
            } else {
                for (i in -1..1) enemyShot(e, 300.0, e.damage * 0.55, 8.0, i * 0.18)
            }
            e.shootCd = (if (e.phase == 2) 2.1 else 3.2) * rageCd
        }
        if (d < e.r + p.r && e.touchCd <= 0) {
            hurtPlayer(e.damage)
            e.touchCd = 0.75
        }
    }

    fun bossRadial(e: Enemy, count: Int) {
        for (i in 0 until count) {
            val a = i.toDouble() / count * TAU + e.angle
            spawnEnemyBullet(e.x, e.y, cos(a) * 250, sin(a) * 250, e.damage * 0.55, 8.0)
        }
        effects.add(Effect("ring", e.x, e.y, 20.0, 180.0, 0.55, 0.55, e.color))
        events.tone(120.0, 0.25, "square", 0.08, 90.0, "boss")
    }

    fun enemyShot(e: Enemy, speed: Double, damage: Double, r: Double, offset: Double = 0.0) {
        val p = p ?: return
        val a = atan2(p.y - e.y, p.x - e.x) + offset
        spawnEnemyBullet(e.x, e.y, cos(a) * speed, sin(a) * speed, damage, r)
    }

    fun spawnEnemyBullet(x: Double, y: Double, vx: Double, vy: Double, damage: Double, r: Double) {
        if (enemyBullets.size >= 320) return
        enemyBullets.add(EnemyBullet(x, y, vx, vy, damage, r))
    }

    fun explodeEnemy(e: Enemy) {
        if (e.dead) return
        val p = p ?: return
        effects.add(Effect("ring", e.x, e.y, 20.0, 110.0, 0.45, 0.45, rgb("#e4be82")))
        if (dist(e.x, e.y, p.x, p.y) < 110 + p.r) hurtPlayer(e.damage)
        e.dead = true
        burst(e.x, e.y, rgb("#e4be82"), 18)
        events.tone(75.0, 0.18, "sawtooth", 0.07, 50.0, "boom")
    }

    // ===================== weapons, bullets, damage =====================
    fun weaponStats(w: Weapon): WeaponStats {
        val key = "${w.id}|${w.tier}|$statCacheKey"
        // cache is cleared on bumpStats(); rebuild is cheap enough so compute directly
        val d = Data.weapon(w.id)
        val t = w.tier
        val p = p!!
        return WeaponStats(
            id = d.id, name = d.name, icon = d.icon, type = d.type,
            damage = d.damage * TIER_MULT_DMG[t] * (1 + p.damagePct),
            cooldown = max(0.055, d.cooldown * TIER_MULT_CD[t] / (1 + p.attackSpeed)),
            range = d.range * (1 + p.rangePct),
            speed = d.speed, spread = d.spread,
            pellets = d.pellets + (if (d.type == "shot") p.extraProjectiles.toInt() else 0),
            pierce = d.pierce + p.pierce.toInt(),
            chain = d.chain + p.chain.toInt(),
            aoe = d.aoe, arc = d.arc, burn = d.burn, knock = d.knock, homing = d.homing,
            count = d.count + t + p.orbit.toInt(),
            color = rgb(d.colorHex)
        )
    }

    fun findTarget(range: Double): Enemy? {
        val p = p ?: return null
        var best: Enemy? = null
        var bd = range
        for (e in enemies) {
            if (e.dead) continue
            val d = dist(p.x, p.y, e.x, e.y) - e.r
            if (d < bd) { bd = d; best = e }
        }
        return best
    }

    fun updateWeapons(dt: Double) {
        val p = p ?: return
        for (w in p.weapons) {
            val s = weaponStats(w)
            w.cooldown -= dt
            if (s.type == "orbit") {
                w.angle += dt * (2.8 + w.tier * 0.35)
                updateOrbitWeapon(w, s)
                continue
            }
            if (w.cooldown > 0) continue
            val target = findTarget(s.range) ?: continue
            val angle = atan2(target.y - p.y, target.x - p.x)
            p.lastAim = angle
            when (s.type) {
                "tesla" -> fireTesla(s, target)
                "melee" -> fireMelee(s, angle)
                else -> fireProjectiles(s, angle)
            }
            w.cooldown = s.cooldown
        }
    }

    fun fireProjectiles(s: WeaponStats, angle: Double) {
        val p = p ?: return
        val count = min(8, s.pellets)
        val spread = s.spread
        for (i in 0 until count) {
            val offset = if (count == 1) rng.rand(spread, -spread)
            else (i.toDouble() / (count - 1) - 0.5) * spread + rng.rand(0.035, -0.035)
            val a = angle + offset
            spawnBullet(p.x + cos(a) * 28, p.y + sin(a) * 28, cos(a) * s.speed, sin(a) * s.speed, s)
        }
        val freq = if (s.id == "smg") 240.0 else if (s.id == "rail") 130.0 else 360.0
        val type = if (s.id == "flame") "sawtooth" else "square"
        val slide = if (s.id == "rail") 500.0 else 80.0
        events.tone(freq, 0.035, type, 0.025, slide, "shot" + s.id)
    }

    fun spawnBullet(x: Double, y: Double, vx: Double, vy: Double, s: WeaponStats) {
        if (bullets.size >= 700) return
        val r = if (s.id == "rocket") 8.0 else if (s.id == "flame") 7.0 else 4.0
        bullets.add(Bullet(x, y, vx, vy, r, s.damage, s.range / s.speed, s.pierce, s.aoe, s.burn, s.homing, s.color))
    }

    fun fireTesla(s: WeaponStats, target: Enemy) {
        val p = p ?: return
        val hit = ArrayList<Enemy>()
        val points = ArrayList<Pair<Double, Double>>()
        points.add(p.x to p.y)
        var current: Enemy? = target
        var dmg = s.damage
        for (n in 0 until max(1, s.chain)) {
            val cur = current ?: break
            hit.add(cur)
            points.add(cur.x to cur.y)
            damageEnemy(cur, dmg, weapon = true)
            dmg *= 0.78
            var next: Enemy? = null
            var bd = 230.0
            for (e in enemies) {
                if (e.dead || e in hit) continue
                val d = dist(cur.x, cur.y, e.x, e.y)
                if (d < bd) { bd = d; next = e }
            }
            current = next
        }
        beams.add(Beam(points, 0.16, 0.16, s.color))
        events.tone(500.0, 0.07, "sawtooth", 0.035, 300.0, "tesla")
    }

    fun fireMelee(s: WeaponStats, angle: Double) {
        val p = p ?: return
        p.lastAim = angle
        effects.add(Effect("arc", p.x, p.y, s.range, 0.0, 0.18, 0.18, s.color, angle, s.arc))
        for (e in enemies) {
            if (e.dead) continue
            val d = dist(p.x, p.y, e.x, e.y)
            val a = atan2(e.y - p.y, e.x - p.x)
            if (d < s.range + e.r && abs(angleDiff(a, angle)) < s.arc / 2) {
                damageEnemy(e, s.damage, weapon = true)
                if (s.knock > 0) {
                    e.x += cos(a) * s.knock
                    e.y += sin(a) * s.knock
                }
            }
        }
        events.tone(if (s.id == "axe") 140.0 else 260.0, 0.07, "triangle", 0.04, 90.0, "melee")
    }

    fun updateOrbitWeapon(w: Weapon, s: WeaponStats) {
        val p = p ?: return
        val count = max(1, s.count)
        for (n in 0 until count) {
            val a = w.angle + n.toDouble() / count * TAU
            val x = p.x + cos(a) * s.range
            val y = p.y + sin(a) * s.range
            for (e in enemies) {
                if (e.dead || e.orbitCd > 0) continue
                if (hypot(e.x - x, e.y - y) < e.r + 13) {
                    damageEnemy(e, s.damage, weapon = true)
                    e.orbitCd = s.cooldown
                }
            }
        }
    }

    private fun buildGrid(): HashMap<Int, MutableList<Enemy>> {
        val grid = HashMap<Int, MutableList<Enemy>>()
        for (e in enemies) {
            if (e.dead) continue
            val k = (e.x / 100).toInt() * 1024 + (e.y / 100).toInt()
            grid.getOrPut(k) { ArrayList() }.add(e)
        }
        return grid
    }

    private fun nearby(grid: HashMap<Int, MutableList<Enemy>>, x: Double, y: Double, r: Double): List<Enemy> {
        val out = ArrayList<Enemy>()
        val minX = ((x - r) / 100).toInt()
        val maxX = ((x + r) / 100).toInt()
        val minY = ((y - r) / 100).toInt()
        val maxY = ((y + r) / 100).toInt()
        for (gx in minX..maxX) for (gy in minY..maxY) {
            val a = grid[gx * 1024 + gy] ?: continue
            out.addAll(a)
        }
        return out
    }

    fun updateBullets(dt: Double, grid: HashMap<Int, MutableList<Enemy>>) {
        val p = p ?: return
        for (b in bullets) {
            if (b.life <= 0) continue
            b.life -= dt
            if (b.homing) {
                val t = findNearest(b, 330.0)
                if (t != null) {
                    val speed = hypot(b.vx, b.vy)
                    val a = atan2(t.y - b.y, t.x - b.x)
                    val cur = atan2(b.vy, b.vx)
                    val na = cur + clamp(angleDiff(a, cur), -dt * 5, dt * 5)
                    b.vx = cos(na) * speed
                    b.vy = sin(na) * speed
                }
            }
            b.x += b.vx * dt
            b.y += b.vy * dt
            if (b.x < -40 || b.y < -40 || b.x > Data.WORLD_W + 40 || b.y > Data.WORLD_H + 40) {
                b.dead = true
                continue
            }
            for (e in nearby(grid, b.x, b.y, b.r + 40)) {
                if (e.dead || e in b.hit) continue
                if (hypot(e.x - b.x, e.y - b.y) < e.r + b.r) {
                    b.hit.add(e)
                    damageEnemy(e, b.damage, weapon = true)
                    if (b.burn > 0) {
                        e.burnTime = 2.2
                        e.burnDps = max(e.burnDps, b.burn * (1 + p.damagePct))
                        e.burnTick = 0.2
                    }
                    if (b.aoe > 0) explodeBullet(b, e)
                    b.pierce--
                    if (b.pierce < 0) {
                        b.dead = true
                        break
                    }
                }
            }
            if (!b.dead && b.life > 0 && rng.next() < 0.35 && particles.size < 180) {
                particles.add(Particle(b.x, b.y, 0.0, 0.0, 0.12, 0.12, b.r, b.color, 0.0, 0.0))
            }
        }
        bullets.removeAll { it.dead || it.life <= 0 }
    }

    fun findNearest(b: Bullet, range: Double): Enemy? {
        var t: Enemy? = null
        var bd = range
        for (e in enemies) {
            if (e.dead || e in b.hit) continue
            val d = dist(b.x, b.y, e.x, e.y)
            if (d < bd) { bd = d; t = e }
        }
        return t
    }

    fun explodeBullet(b: Bullet, direct: Enemy) {
        effects.add(Effect("ring", b.x, b.y, 10.0, b.aoe, 0.28, 0.28, rgb("#d18b45")))
        for (e in enemies) {
            if (e.dead || e === direct) continue
            if (dist(b.x, b.y, e.x, e.y) < b.aoe + e.r) damageEnemy(e, b.damage * 0.7, weapon = true, noSteal = true)
        }
        burst(b.x, b.y, rgb("#d18b45"), 12)
        events.tone(90.0, 0.1, "sawtooth", 0.04, 50.0, "rocket")
    }

    fun updateEnemyBullets(dt: Double) {
        val p = p ?: return
        for (b in enemyBullets) {
            b.life -= dt
            b.x += b.vx * dt
            b.y += b.vy * dt
            if (b.life > 0 && hypot(b.x - p.x, b.y - p.y) < b.r + p.r) {
                hurtPlayer(b.damage)
                b.life = 0.0
            }
        }
        enemyBullets.removeAll { it.life <= 0 || it.x < -50 || it.y < -50 || it.x > Data.WORLD_W + 50 || it.y > Data.WORLD_H + 50 }
    }

    fun damageEnemy(
        e: Enemy?, amount: Double, noCrit: Boolean = false, noSteal: Boolean = false,
        weapon: Boolean = false, burn: Boolean = false
    ) {
        if (e == null || e.dead) return
        val p = p ?: return
        val r = run ?: return
        var damage = amount
        var crit = false
        if (!noCrit && rng.next() < p.crit) { damage *= 2; crit = true }
        if (e.boss) damage *= 1 + p.bossDamage
        if (e.elite == "armored") damage *= 0.78
        if (!e.boss && p.execute > 0 && e.hp / e.maxHp < p.execute) damage = e.hp + 1
        val actual = min(e.hp, damage)
        e.hp -= damage
        e.hitFlash = 0.07
        r.damage += actual
        if (weapon && !noSteal && rng.next() < p.lifeSteal) healPlayer(1.0)
        addText(e.x, e.y - e.r, (if (crit) "✦ " else "") + damage.roundToLong(),
            if (crit) rgb("#e4be82") else rgb("#f5f5f3"), if (crit) 19f else 12f)
        if (crit && damage >= 20) hitStop(0.03)
        if (e.hp <= 0) killEnemy(e)
    }

    fun killEnemy(e: Enemy) {
        if (e.dead) return
        val r = run ?: return
        e.dead = true
        r.kills++
        burst(e.x, e.y, e.color, if (e.boss) 38 else if (e.mini) 26 else 8)
        if (e.boss) hitStop(0.05) else if (e.mini || e.elite != null) hitStop(0.04)
        val diff = Data.DIFFICULTIES[r.difficulty]
        if (rng.next() < 0.9 || e.elite != null || e.boss || e.mini)
            spawnDrop("shard", e.x, e.y, max(1.0, (e.xp * diff.reward).roundToLong().toDouble()))
        if (rng.next() < 0.08) spawnDrop("heal", e.x + rng.rand(20.0, -20.0), e.y + rng.rand(20.0, -20.0), 20.0)
        if ((e.elite != null && rng.next() < 0.3) || e.boss || e.mini) spawnDrop("chest", e.x + 12, e.y, 1.0)
        if (e.kind == "splitter") {
            for (i in 0 until 2) {
                val n = spawnEnemy("swarm", e.x + rng.rand(35.0, -35.0), e.y + rng.rand(35.0, -35.0))
                n?.let { it.maxHp *= 0.7; it.hp = it.maxHp }
            }
        }
        if (e.boss) {
            r.bossDead = true
            r.endRequested = "boss"
            boss = null
        }
        events.tone(if (e.boss) 70.0 else 180.0, if (e.boss) 0.35 else 0.035, "triangle",
            if (e.boss) 0.1 else 0.018, if (e.boss) 180.0 else -30.0, if (e.boss) "bossdown" else "death")
    }

    fun hurtPlayer(amount: Double) {
        val p = p ?: return
        if (p.god || p.invuln > 0 || state != Screen.PLAYING) return
        if (rng.next() < p.dodge) {
            addText(p.x, p.y - 30, "闪避", rgb("#c3d6cc"), 15f)
            p.invuln = 0.25
            return
        }
        if (p.shield > 0) {
            p.shield -= 1
            p.invuln = 0.45
            effects.add(Effect("ring", p.x, p.y, 20.0, 70.0, 0.3, 0.3, rgb("#7fa6c0")))
            events.toast("护盾抵挡了一次伤害")
            return
        }
        val armorFactor = if (p.armor >= 0) 100.0 / (100.0 + p.armor * 7) else 1.0 + (-p.armor) * 0.06
        val damage = max(1.0, amount * armorFactor * (1 + p.damageTaken))
        p.hp -= damage
        p.invuln = 0.5
        run?.let { it.taken += damage }
        shake = if (settings.shake) min(16.0, shake + 7) else 0.0
        addText(p.x, p.y - 32, "-${damage.roundToLong()}", rgb("#d5a7b1"), 18f)
        events.vibrate(35)
        events.tone(105.0, 0.11, "sawtooth", 0.08, -45.0, "hurt")
        if (p.hp <= 0) {
            p.hp = 0.0
            showResult(false)
        }
    }

    fun healPlayer(v: Double) {
        val p = p ?: return
        if (p.hp >= p.maxHp) return
        val actual = min(v, p.maxHp - p.hp)
        p.hp += actual
        if (actual >= 2) addText(p.x, p.y - 30, "+${actual.roundToLong()}", rgb("#7ea396"), 13f)
    }

    // ===================== drops =====================
    fun spawnDrop(type: String, x: Double, y: Double, value: Double) {
        if (drops.size >= 400) {
            if (type == "shard") {
                val s = drops.firstOrNull { it.type == "shard" }
                if (s != null) { s.value += value; return }
            }
            return
        }
        val d = Drop(type, x, y, value)
        d.vx = rng.rand(80.0, -80.0)
        d.vy = rng.rand(80.0, -80.0)
        drops.add(d)
    }

    fun updateDrops(dt: Double) {
        val p = p ?: return
        val pickup = 115.0 * (1 + p.pickupPct)
        for (d in drops) {
            if (d.taken) continue
            d.x += d.vx * dt
            d.y += d.vy * dt
            d.vx *= 0.9
            d.vy *= 0.9
            val dx = p.x - d.x
            val dy = p.y - d.y
            val dd = hypot(dx, dy).let { if (it == 0.0) 1.0 else it }
            if (dd < pickup) {
                val speed = 420 + (pickup - dd) * 4
                d.x += dx / dd * speed * dt
                d.y += dy / dd * speed * dt
            }
            if (dd < p.r + d.r + 5) {
                collectDrop(d)
                d.taken = true
            }
        }
        drops.removeAll { it.taken }
    }

    fun collectDrop(d: Drop) {
        val p = p ?: return
        when (d.type) {
            "shard" -> {
                p.coins += d.value
                gainXp(d.value)
                burst(d.x, d.y, rgb("#e4be82"), 4)
                events.tone(540.0, 0.025, "sine", 0.014, 80.0, "pickup")
            }
            "heal" -> {
                healPlayer(d.value)
                burst(d.x, d.y, rgb("#7ea396"), 6)
                events.tone(480.0, 0.12, "sine", 0.05, 250.0, "heal")
            }
            else -> {
                val rarity = rollRarity(p.luck + 15)
                val pool = Data.ITEMS.filter { it.rarity == rarity }
                val item = rng.pick(if (pool.isNotEmpty()) pool else Data.ITEMS)
                applyMods(p, item.mods)
                p.items[item.id] = (p.items[item.id] ?: 0) + 1
                events.toast("宝箱：${item.name} · ${item.desc}")
                events.tone(620.0, 0.25, "triangle", 0.09, 400.0, "chest")
            }
        }
    }

    // ===================== main tick =====================
    fun tick(dt: Double) {
        if (state != Screen.PLAYING) return
        if (hitStop > 0) { hitStop -= dt; return }
        updateGame(dt)
    }

    fun updateGame(dt: Double) {
        val r = run ?: return
        val p = p ?: return
        p._px = p.x; p._py = p.y
        for (e in enemies) { e._px = e.x; e._py = e.y }
        for (b in bullets) { b._px = b.x; b._py = b.y }
        for (b in enemyBullets) { b._px = b.x; b._py = b.y }
        r.time += dt
        r.waveTime = max(0.0, r.waveTime - dt)
        p.invuln = max(0.0, p.invuln - dt)
        if (p.regen > 0) healPlayer(p.regen * dt)
        updateSpawning(dt)
        var mx = moveX
        var my = moveY
        val md = hypot(mx, my)
        if (md > 1) { mx /= md; my /= md }
        val speed = p.baseSpeed * (1 + p.speedPct)
        p.x = clamp(p.x + mx * speed * dt, p.r, Data.WORLD_W - p.r)
        p.y = clamp(p.y + my * speed * dt, p.r, Data.WORLD_H - p.r)
        updateWeapons(dt)
        updateEnemies(dt)
        val grid = buildGrid()
        updateBullets(dt, grid)
        updateEnemyBullets(dt)
        updateDrops(dt)
        updateFx(dt)
        enemies.removeAll { it.dead }
        if (r.endRequested != null) {
            endWave()
        } else if (p.pendingLevels > 0 && state == Screen.PLAYING && !r.skipLevelUp) {
            showLevelUp("playing")
        }
    }

    fun updateFx(dt: Double) {
        val pit = particles.iterator()
        while (pit.hasNext()) {
            val a = pit.next()
            a.life -= dt
            a.x += a.vx * dt; a.y += a.vy * dt
            a.vx *= 0.96; a.vy *= 0.96
            a.rot += a.spin * 0.016
            if (a.life <= 0) pit.remove()
        }
        val tit = texts.iterator()
        while (tit.hasNext()) {
            val a = tit.next()
            a.life -= dt
            a.x += a.vx * dt; a.y += a.vy * dt
            a.vx *= 0.96; a.vy *= 0.96
            if (a.life <= 0) tit.remove()
        }
        effects.removeAll { it.life - dt <= 0 || run { it.life -= dt; it.life <= 0 } }
        val bit = beams.iterator()
        while (bit.hasNext()) {
            val a = bit.next()
            a.life -= dt
            if (a.life <= 0) bit.remove()
        }
        shake = max(0.0, shake - dt * 24)
    }

    fun burst(x: Double, y: Double, color: Int, count: Int) {
        val cap = if (lowFx) 120 else 350
        var i = 0
        while (i < count && particles.size < cap) {
            val a = rng.rand(TAU)
            val s = rng.rand(180.0, 35.0)
            particles.add(Particle(x, y, cos(a) * s, sin(a) * s, rng.rand(0.55, 0.2), 0.55,
                rng.rand(6.0, 2.0), color, rng.rand(TAU), rng.rand(10.0, -10.0)))
            i++
        }
    }

    fun hitStop(t: Double) {
        if (!settings.shake || lowFx || settings.fx == "low" || reduceMotion) return
        if (clockMs - hitAt < 90) return
        hitAt = clockMs
        hitStop = max(hitStop, t)
    }

    fun addText(x: Double, y: Double, text: String, color: Int, size: Float) {
        for (t in texts) {
            if (t.text == text && abs(t.x - x) < 34 && abs(t.y - y) < 34) {
                t.life = max(t.life, 0.45)
                t.x = (t.x + x) / 2
                t.y = (t.y + y) / 2
                return
            }
        }
        if (texts.size > 80) texts.removeAt(0)
        texts.add(FloatText(x, y, rng.rand(15.0, -15.0), -42.0, 0.65, 0.65, text, color, size, size >= 15f))
    }

    // ===================== stats rows =====================
    data class StatRow(val label: String, val value: String, val suffix: String, val level: Int, val group: String, val capped: Boolean)

    private fun modCapped(k: String): Boolean {
        val mx = STAT_CAPS[k] ?: return false
        return ((p?.let { statValue(k) } ?: 0.0)) >= mx - 1e-9
    }

    private fun allCapped(mods: Map<String, Double>): Boolean {
        if (mods.isEmpty()) return false
        return mods.keys.all { modCapped(it) }
    }

    private fun statValue(k: String): Double {
        val p = p ?: return 0.0
        return when (k) {
            "dodge" -> p.dodge; "crit" -> p.crit; "lifeSteal" -> p.lifeSteal
            "execute" -> p.execute; "luck" -> p.luck; else -> 0.0
        }
    }

    private fun levelOf(k: String, v: Double): Int {
        val mx = STAT_CAPS[k]
        if (mx != null && v >= mx - 1e-9) return 2
        return if (v > 0) 1 else if (v < 0) -1 else 0
    }

    fun statRows(): List<StatRow> {
        val p = p ?: return emptyList()
        val pc = { v: Double -> "${(v * 100).roundToInt()}%" }
        val sg = { v: Double -> (if (v > 0) "+" else "") + (v * 100).roundToInt() + "%" }
        val rows = ArrayList<StatRow>(24)
        fun add(label: String, value: String, suffix: String, level: Int, group: String, capped: Boolean = false) {
            rows.add(StatRow(label, value, suffix, level, group, capped))
        }
        // 生存 6
        add("最大生命", "${p.maxHp.roundToInt()}", if (p.regen > 0) " +${num(p.regen)}/秒恢复" else "", if (p.maxHp > 0) 1 else 0, "生存")
        add("护盾", "${p.shield.roundToInt()}", "", if (p.shield > 0) 1 else 0, "生存")
        add("护甲", "${p.armor.roundToInt()}", "", if (p.armor > 0) 1 else if (p.armor < 0) -1 else 0, "生存")
        add("闪避", pc(p.dodge), if (modCapped("dodge")) "（已达上限）" else "", levelOf("dodge", p.dodge), "生存", modCapped("dodge"))
        add("生命偷取", pc(p.lifeSteal), if (modCapped("lifeSteal")) "（已达上限）" else "", levelOf("lifeSteal", p.lifeSteal), "生存", modCapped("lifeSteal"))
        val spd = p.baseSpeed * (1 + p.speedPct)
        add("移动速度", "${spd.roundToInt()}", if (p.speedPct != 0.0) " " + sg(p.speedPct) else "", if (spd > 0) 1 else if (spd < 0) -1 else 0, "生存")
        // 输出 11
        add("伤害", sg(p.damagePct), "", if (p.damagePct > 0) 1 else if (p.damagePct < 0) -1 else 0, "输出")
        add("攻击速度", sg(p.attackSpeed), "", if (p.attackSpeed > 0) 1 else if (p.attackSpeed < 0) -1 else 0, "输出")
        add("暴击率", pc(p.crit), if (modCapped("crit")) "（已达上限）" else "", levelOf("crit", p.crit), "输出", modCapped("crit"))
        add("攻击范围", sg(p.rangePct), "", if (p.rangePct > 0) 1 else if (p.rangePct < 0) -1 else 0, "输出")
        add("额外弹丸", "${p.extraProjectiles.roundToInt()}", "", if (p.extraProjectiles > 0) 1 else 0, "输出")
        add("穿透", "${p.pierce.roundToInt()}", "", if (p.pierce > 0) 1 else 0, "输出")
        add("连锁", "${p.chain.roundToInt()}", "", if (p.chain > 0) 1 else 0, "输出")
        add("环绕体", "${p.orbit.roundToInt()}", "", if (p.orbit > 0) 1 else 0, "输出")
        add("处决阈值", pc(p.execute), if (modCapped("execute")) "（已达上限）" else "", levelOf("execute", p.execute), "输出", modCapped("execute"))
        add("首领伤害", sg(p.bossDamage), "", if (p.bossDamage > 0) 1 else 0, "输出")
        add("承受伤害", sg(p.damageTaken), "", if (p.damageTaken > 0) 1 else if (p.damageTaken < 0) -1 else 0, "输出")
        // 收益 6
        add("幸运", "${p.luck.roundToInt()}%", if (modCapped("luck")) "（已达上限）" else "", levelOf("luck", p.luck), "收益", modCapped("luck"))
        add("收获", "${p.harvesting.roundToInt()}", "", if (p.harvesting > 0) 1 else 0, "收益")
        add("利息", sg(p.interest), "", if (p.interest > 0) 1 else 0, "收益")
        add("星屑收益", sg(p.economy), "", if (p.economy > 0) 1 else 0, "收益")
        add("经验加成", sg(p.xpGain), "", if (p.xpGain > 0) 1 else 0, "收益")
        add("拾取范围", sg(p.pickupPct), "", if (p.pickupPct > 0) 1 else 0, "收益")
        return rows
    }

    fun weaponOrder(): List<Int> {
        val p = p ?: return emptyList()
        return p.weapons.indices.sortedWith(compareByDescending<Int> { p.weapons[it].tier }
            .thenByDescending { Data.weapon(p.weapons[it].id).damage })
    }

    companion object {
        val STAT_CAPS = mapOf("dodge" to 0.6, "crit" to 0.8, "lifeSteal" to 0.5, "execute" to 0.3, "luck" to 75.0)
    }
}
