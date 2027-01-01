package com.starfall.survivor.core

enum class Screen { MENU, SELECT, PLAYING, LEVELUP, SHOP, PAUSED, RESULT }

data class Settings(
    var volume: Double = 0.45,
    var mute: Boolean = false,
    var music: Double = 0.4,
    var musicMute: Boolean = false,
    var shake: Boolean = true,
    var vibration: Boolean = true,
    var stick: String = "float",       // "float" | "fixed"
    var stickX: Double = -1.0,          // normalized [0,1] of screen width; <0 = default
    var stickY: Double = -1.0,
    var fx: String = "high"             // "high" | "mid" | "low"
)

data class BestRecord(
    var wave: Int = 0,
    var kills: Int = 0,
    var time: Double = 0.0,
    var win: Boolean = false
)

/** Deterministic RNG mirroring the original mulberry32 so numeric behaviour is reproducible. */
class Rng(seed: Long = System.nanoTime()) {
    private var state: Int = seed.toInt()
    fun next(): Double {
        state += 0x6D2B79F5
        var t = state
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0
    }
    fun rand(a: Double, b: Double = 0.0): Double = b + next() * (a - b)
    fun randInt(n: Int): Int = (next() * n).toInt().coerceIn(0, n - 1)
    fun <T> pick(list: List<T>): T = list[randInt(list.size)]
    fun chance(p: Double): Boolean = next() < p
}

class Weapon(var id: String, var tier: Int = 0, var cooldown: Double = 0.0, var angle: Double = 0.0)

class Player(heroId: String) {
    var x: Double = Data.WORLD_W / 2
    var y: Double = Data.WORLD_H / 2
    val r: Double = Data.PLAYER_R
    var maxHp: Double = 110.0
    var hp: Double = 110.0
    var baseSpeed: Double = 235.0
    var speedPct: Double = 0.0
    var damagePct: Double = 0.0
    var attackSpeed: Double = 0.0
    var rangePct: Double = 0.0
    var armor: Double = 0.0
    var dodge: Double = 0.0
    var crit: Double = 0.05
    var regen: Double = 0.0
    var lifeSteal: Double = 0.0
    var luck: Double = 0.0
    var pickupPct: Double = 0.0
    var xpGain: Double = 0.0
    var economy: Double = 0.0
    var harvesting: Double = 0.0
    var extraProjectiles: Double = 0.0
    var pierce: Double = 0.0
    var chain: Double = 0.0
    var orbit: Double = 0.0
    var shieldMax: Double = 0.0
    var shield: Double = 0.0
    var bossDamage: Double = 0.0
    var execute: Double = 0.0
    var interest: Double = 0.0
    var damageTaken: Double = 0.0
    var coins: Double = 0.0
    var xp: Double = 0.0
    var level: Int = 1
    var nextXp: Int = 14
    var pendingLevels: Int = 0
    val weapons: MutableList<Weapon> = mutableListOf()
    val items: MutableMap<String, Int> = linkedMapOf()
    var invuln: Double = 0.0
    var lastAim: Double = 0.0
    var god: Boolean = false
    var heroId: String = heroId
    var _px: Double = x
    var _py: Double = y
}

class Enemy(
    var kind: String, var x: Double, var y: Double, var r: Double,
    var maxHp: Double, var hp: Double, var speed: Double, var damage: Double,
    var xp: Double, var color: Int, var elite: String? = null
) {
    var dead: Boolean = false
    var hitFlash: Double = 0.0
    var touchCd: Double = 0.0
    var shootCd: Double = 0.0
    var specialCd: Double = 0.0
    var mode: String = "move"
    var modeTime: Double = 0.0
    var vx: Double = 0.0
    var vy: Double = 0.0
    var angle: Double = 0.0
    var orbitCd: Double = 0.0
    var burnTime: Double = 0.0
    var burnDps: Double = 0.0
    var burnTick: Double = 0.0
    var boss: Boolean = false
    var mini: Boolean = false
    var phase: Int = 1
    var _px: Double = x
    var _py: Double = y
}

class Bullet(
    var x: Double, var y: Double, var vx: Double, var vy: Double, var r: Double,
    var damage: Double, var life: Double, var pierce: Int, var aoe: Double,
    var burn: Double, var homing: Boolean, var color: Int
) {
    val hit: MutableSet<Enemy> = mutableSetOf()
    var _px: Double = x
    var _py: Double = y
    var dead: Boolean = false
}

class EnemyBullet(
    var x: Double, var y: Double, var vx: Double, var vy: Double,
    var damage: Double, var r: Double, var life: Double = 5.0
) {
    var _px: Double = x
    var _py: Double = y
}

class Drop(
    var type: String, var x: Double, var y: Double, var value: Double
) {
    val r: Double = if (type == "chest") 14.0 else 9.0
    var vx: Double = 0.0
    var vy: Double = 0.0
    var taken: Boolean = false
}

class Particle(
    var x: Double, var y: Double, var vx: Double, var vy: Double,
    var life: Double, var max: Double, var size: Double, var color: Int,
    var rot: Double, var spin: Double
)

class FloatText(
    var x: Double, var y: Double, var vx: Double, var vy: Double,
    var life: Double, var max: Double, var text: String, var color: Int,
    var size: Float, var pop: Boolean
)

class Effect(
    var kind: String, var x: Double, var y: Double, var r: Double, var maxR: Double,
    var life: Double, var max: Double, var color: Int = 0,
    var angle: Double = 0.0, var arc: Double = 0.0
)

class Beam(val points: List<Pair<Double, Double>>, var life: Double, val max: Double, val color: Int)

class Offer(
    var kind: String,          // "weapon" | "item"
    var refId: String,
    var tier: Int,
    var cost: Int,
    var sold: Boolean = false,
    var locked: Boolean = false,
    var slot: Int = -1
)

class ShopState(
    var offers: MutableList<Offer?> = mutableListOf(null, null, null, null),
    var rerolls: Int = 0
)

class Run(
    var difficulty: Int,
    var wave: Int = 0,
    var time: Double = 0.0,
    var kills: Int = 0,
    var damage: Double = 0.0,
    var taken: Double = 0.0,
    var endless: Boolean = false,
    var waveTime: Double = 0.0,
    var waveDuration: Double = 0.0,
    var spawnTimer: Double = 0.0,
    var bossSpawned: Boolean = false,
    var miniSpawned: Boolean = false,
    var bossDead: Boolean = false,
    var endRequested: String? = null,
    var enrage: Boolean = false,
    var rerolls: Int = 0,
    var skipLevelUp: Boolean = false,
    var skipShopOnce: Boolean = false,
    var lockedOffers: List<Offer>? = null,
    var skipShopRecorded: Boolean = false
)

class WeaponStats(
    val id: String, val name: String, val icon: String, val type: String,
    val damage: Double, val cooldown: Double, val range: Double,
    val speed: Double, val spread: Double, val pellets: Int,
    val pierce: Int, val chain: Int, val aoe: Double, val arc: Double,
    val burn: Double, val knock: Double, val homing: Boolean,
    val count: Int, val color: Int
)

class GainInfo(val name: String, val desc: String, val rarity: Int)
