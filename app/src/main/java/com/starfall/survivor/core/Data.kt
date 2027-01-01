package com.starfall.survivor.core

import kotlin.math.roundToInt

/** Convert "#rrggbb" to opaque ARGB int. Pure Kotlin so unit tests don't need Android. */
fun rgb(hex: String): Int = (0xFF000000L or hex.removePrefix("#").toLong(16)).toInt()

fun pct(v: Double): String {
    val n = (v * 100).roundToInt()
    return (if (n > 0) "+" else "") + n + "%"
}

/** Formats 2.5% as "2.5%" and 25% as "25%" (used in item/upgrade descriptions). */
fun pctFine(v: Double): String {
    val x = v * 100
    val r = Math.round(x * 10) / 10.0
    val s = if (r == r.toLong().toDouble()) r.toLong().toString() else r.toString()
    return (if (r > 0) "+" else "") + s + "%"
}

fun num(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

val MOD_LABELS: Map<String, (Double) -> String> = mapOf(
    "maxHp" to { v -> "生命 ${if (v > 0) "+" else ""}${num(v)}" },
    "damagePct" to { v -> "伤害 ${pctFine(v)}" },
    "attackSpeed" to { v -> "攻速 ${pctFine(v)}" },
    "rangePct" to { v -> "射程 ${pctFine(v)}" },
    "speedPct" to { v -> "移速 ${pctFine(v)}" },
    "armor" to { v -> "护甲 ${if (v > 0) "+" else ""}${num(v)}" },
    "dodge" to { v -> "闪避 ${pctFine(v)}" },
    "crit" to { v -> "暴击 ${pctFine(v)}" },
    "regen" to { v -> "每秒回复 ${if (v > 0) "+" else ""}${num(v)}" },
    "lifeSteal" to { v -> "吸血 ${pctFine(v)}" },
    "luck" to { v -> "幸运 ${if (v > 0) "+" else ""}${num(v)}%" },
    "pickupPct" to { v -> "拾取范围 ${pctFine(v)}" },
    "xpGain" to { v -> "经验 ${pctFine(v)}" },
    "economy" to { v -> "经济 ${pctFine(v)}" },
    "harvesting" to { v -> "每波星屑 +${num(v)}" },
    "extraProjectiles" to { v -> "投射物 +${num(v)}" },
    "pierce" to { v -> "贯穿 +${num(v)}" },
    "chain" to { v -> "连锁 +${num(v)}" },
    "orbit" to { v -> "环绕体 +${num(v)}" },
    "shield" to { v -> "每波护盾 +${num(v)}" },
    "bossDamage" to { v -> "Boss 伤害 ${pctFine(v)}" },
    "execute" to { v -> "斩杀线 ${pctFine(v)}" },
    "interest" to { v -> "每波利息 ${pctFine(v)}" },
    "damageTaken" to { v -> "承受伤害 ${pctFine(v)}" }
)

fun describe(mods: Map<String, Double>): String =
    mods.entries.joinToString("，") { (k, v) -> MOD_LABELS[k]?.invoke(v) ?: "$k $v" }

fun modsOf(vararg pairs: Pair<String, Double>): Map<String, Double> = linkedMapOf(*pairs)

val RARITY_NAMES = listOf("普通", "稀有", "史诗", "传说")
val ROMAN = listOf("Ⅰ", "Ⅱ", "Ⅲ", "Ⅳ")
val TIER_MULT_DMG = doubleArrayOf(1.0, 1.55, 2.25, 3.2)
val TIER_MULT_CD = doubleArrayOf(1.0, 0.94, 0.87, 0.78)
val TIER_PRICE = doubleArrayOf(1.0, 1.8, 2.8, 4.0)
val RECYCLE_MULT = doubleArrayOf(0.35, 0.65, 1.1, 1.8)

data class Hero(
    val id: String, val name: String, val weapon: String, val desc: String,
    val mods: Map<String, Double>, val tintHex: String
)

data class WeaponDef(
    val id: String, val name: String, val icon: String, val type: String,
    val damage: Double, val cooldown: Double, val range: Double,
    val speed: Double = 0.0, val spread: Double = 0.0, val pellets: Int = 1,
    val pierce: Int = 0, val aoe: Double = 0.0, val burn: Double = 0.0,
    val homing: Boolean = false, val chain: Int = 0, val arc: Double = 0.0,
    val knock: Double = 0.0, val count: Int = 0, val colorHex: String,
    val price: Int, val desc: String
)

data class Item(
    val id: String, val name: String, val rarity: Int,
    val mods: Map<String, Double>, val desc: String, val price: Int
)

data class Upgrade(
    val id: String, val name: String, val rarity: Int,
    val mods: Map<String, Double>, val desc: String
)

data class EnemyDef(
    val kind: String, val name: String, val r: Double, val hp: Double, val speed: Double,
    val damage: Double, val xp: Double, val sprite: String, val tintHex: String
)

data class Difficulty(
    val id: String, val name: String, val hp: Double, val damage: Double,
    val spawn: Double, val reward: Double
)

object Data {
    const val WORLD_W = 1600.0
    const val WORLD_H = 900.0
    const val PLAYER_R = 22.0
    const val VERSION = "2.0.0"

    val HEROES = listOf(
        Hero("voyager", "远航者", "pulse", "生命 +15，经验获取 +10%", modsOf("maxHp" to 15.0, "xpGain" to 0.1), "#8fbedc"),
        Hero("bastion", "堡垒", "axe", "生命 +45，护甲 +4，移速 −12%", modsOf("maxHp" to 45.0, "armor" to 4.0, "speedPct" to -0.12), "#e4be82"),
        Hero("swift", "流光", "smg", "移速 +18%，攻速 +10%，生命 −15", modsOf("speedPct" to 0.18, "attackSpeed" to 0.1, "maxHp" to -15.0), "#edf3f7"),
        Hero("lucky", "拾星者", "wand", "幸运 +40，经济 +15%，生命 −10", modsOf("luck" to 40.0, "economy" to 0.15, "maxHp" to -10.0), "#c1b3d2"),
        Hero("berserker", "赤潮", "spear", "伤害 +25%，吸血 +4%，生命 −10", modsOf("damagePct" to 0.25, "lifeSteal" to 0.04, "maxHp" to -10.0), "#d5a7b1"),
        Hero("engineer", "织光者", "tesla", "射程 +15%，护甲 +1，移速 −5%", modsOf("rangePct" to 0.15, "armor" to 1.0, "speedPct" to -0.05), "#7ea396")
    )

    val WEAPONS = listOf(
        WeaponDef("pulse", "脉冲手枪", "pistol", "shot", 18.0, 0.68, 560.0, speed = 760.0, colorHex = "#9cc4d8", price = 22, desc = "稳定的中程能量弹。"),
        WeaponDef("smg", "蜂群冲锋枪", "smg", "shot", 6.0, 0.21, 470.0, speed = 820.0, spread = 0.11, colorHex = "#c2d4e0", price = 28, desc = "高射速，适合清理小型敌人。"),
        WeaponDef("shotgun", "星散霰弹枪", "shot", "shot", 8.0, 1.25, 390.0, speed = 720.0, pellets = 5, spread = 0.52, colorHex = "#e4be82", price = 36, desc = "近距发射多枚弹丸。"),
        WeaponDef("rail", "磁轨98K", "rail", "shot", 44.0, 1.7, 850.0, speed = 1200.0, pierce = 4, colorHex = "#edf3f7", price = 45, desc = "低速高伤，贯穿多个目标。"),
        WeaponDef("rocket", "陨星火箭", "rocket", "shot", 34.0, 1.85, 650.0, speed = 470.0, aoe = 100.0, colorHex = "#dfb39e", price = 48, desc = "命中后造成范围爆炸。"),
        WeaponDef("flame", "离子火焰", "flame", "shot", 6.0, 0.14, 270.0, speed = 430.0, spread = 0.22, pierce = 2, burn = 5.0, colorHex = "#d5a7b1", price = 38, desc = "短程穿透并附加持续灼烧。"),
        WeaponDef("tesla", "电弧线圈", "coil", "tesla", 21.0, 1.15, 450.0, chain = 3, colorHex = "#c2d4e0", price = 44, desc = "闪电在邻近敌人之间跳跃。"),
        WeaponDef("wand", "异光法杖", "staff", "shot", 22.0, 1.02, 590.0, speed = 440.0, homing = true, colorHex = "#c1b3d2", price = 35, desc = "自动追踪目标的星辉弹。"),
        WeaponDef("spear", "量子长矛", "spear", "melee", 29.0, 0.92, 150.0, arc = 0.8, knock = 35.0, colorHex = "#c3d6cc", price = 26, desc = "窄范围高伤突刺。"),
        WeaponDef("axe", "重力战斧", "axe", "melee", 42.0, 1.42, 155.0, arc = 2.25, knock = 95.0, colorHex = "#e4be82", price = 32, desc = "大范围横扫并击退敌人。"),
        WeaponDef("blade", "回旋刃", "blade", "orbit", 15.0, 0.34, 92.0, count = 2, colorHex = "#c3d6cc", price = 34, desc = "环绕自身，持续切割近敌。"),
        WeaponDef("saw", "星环锯", "saw", "orbit", 11.0, 0.25, 126.0, count = 1, colorHex = "#e2d4b7", price = 40, desc = "更大的环绕半径与高速攻击。")
    )

    private fun item(id: String, name: String, rarity: Int, mods: Map<String, Double>): Item =
        Item(id, name, rarity, mods, describe(mods), 18 + rarity * 17)

    val ITEMS = listOf(
        item("alloy", "复合装甲", 0, modsOf("maxHp" to 15.0, "armor" to 1.0)),
        item("scope", "星光瞄镜", 0, modsOf("rangePct" to 0.12, "damagePct" to 0.04)),
        item("coffee", "浓缩燃料", 0, modsOf("speedPct" to 0.08)),
        item("trigger", "轻量扳机", 0, modsOf("attackSpeed" to 0.08)),
        item("luckyChip", "幸运芯片", 0, modsOf("luck" to 12.0)),
        item("magnet", "磁性核心", 0, modsOf("pickupPct" to 0.3)),
        item("regen", "修复纳米", 0, modsOf("regen" to 0.7)),
        item("crit", "弱点透镜", 0, modsOf("crit" to 0.06)),
        item("coupon", "回收手册", 0, modsOf("economy" to 0.1)),
        item("xp", "学习模组", 0, modsOf("xpGain" to 0.12)),
        item("dodge", "相位靴", 1, modsOf("dodge" to 0.05, "speedPct" to 0.04)),
        item("vampire", "血色导管", 1, modsOf("lifeSteal" to 0.025)),
        item("harvest", "战后回收", 1, modsOf("harvesting" to 9.0)),
        item("pierce", "穿透弹头", 1, modsOf("pierce" to 1.0)),
        item("chain", "连锁模块", 1, modsOf("chain" to 1.0)),
        item("glass", "玻璃核心", 1, modsOf("damagePct" to 0.25, "armor" to -2.0)),
        item("heavy", "坚毅外壳", 1, modsOf("armor" to 4.0, "speedPct" to -0.08)),
        item("hunter", "猎头协议", 1, modsOf("crit" to 0.14, "attackSpeed" to -0.05)),
        item("reactor", "微型反应堆", 1, modsOf("attackSpeed" to 0.16, "maxHp" to -8.0)),
        item("bloodGear", "血色齿轮", 1, modsOf("damagePct" to 0.14, "maxHp" to -6.0)),
        item("shield", "应急护盾", 1, modsOf("shield" to 1.0)),
        item("interest", "储蓄晶体", 1, modsOf("interest" to 0.08)),
        item("boss", "巨物猎手", 1, modsOf("bossDamage" to 0.22)),
        item("orbital", "轨道扩增", 2, modsOf("orbit" to 1.0)),
        item("multishot", "扩容弹仓", 2, modsOf("extraProjectiles" to 1.0, "damagePct" to -0.08)),
        item("execute", "终结芯片", 2, modsOf("execute" to 0.06, "damagePct" to 0.08)),
        item("juggernaut", "不动核心", 2, modsOf("maxHp" to 40.0, "armor" to 3.0, "speedPct" to -0.1)),
        item("storm", "风暴线圈", 2, modsOf("attackSpeed" to 0.22, "chain" to 1.0)),
        item("sniper", "超视距模组", 2, modsOf("rangePct" to 0.28, "crit" to 0.08)),
        item("berserk", "危险合约", 2, modsOf("damagePct" to 0.32, "damageTaken" to 0.12)),
        item("phoenix", "复苏星核", 2, modsOf("regen" to 2.0, "maxHp" to 20.0)),
        item("greed", "黄金蜂巢", 2, modsOf("economy" to 0.25, "luck" to 20.0)),
        item("assassin", "影袭模组", 2, modsOf("crit" to 0.18, "speedPct" to 0.1)),
        item("fortress", "星域要塞", 3, modsOf("armor" to 7.0, "maxHp" to 55.0)),
        item("singularity", "奇点弹芯", 3, modsOf("damagePct" to 0.2)),
        item("overclock", "超频矩阵", 3, modsOf("attackSpeed" to 0.35)),
        item("vital", "生命熔炉", 3, modsOf("maxHp" to 65.0, "regen" to 1.5)),
        item("destiny", "命运罗盘", 3, modsOf("luck" to 55.0, "crit" to 0.12)),
        item("arsenal", "全能武装", 3, modsOf("damagePct" to 0.25, "rangePct" to 0.18)),
        item("ghost", "幽灵协议", 3, modsOf("dodge" to 0.14, "speedPct" to 0.16)),
        item("bloodMoon", "血月核心", 3, modsOf("lifeSteal" to 0.07, "damagePct" to 0.18)),
        item("wealth", "星际金库", 3, modsOf("economy" to 0.35, "harvesting" to 15.0, "interest" to 0.08))
    )

    private fun upgrade(id: String, name: String, rarity: Int, mods: Map<String, Double>): Upgrade =
        Upgrade(id, name, rarity, mods, describe(mods))

    val UPGRADES = listOf(
        upgrade("uhp", "生命强化", 0, modsOf("maxHp" to 12.0)),
        upgrade("udmg", "火力校准", 0, modsOf("damagePct" to 0.08)),
        upgrade("uasp", "快速装填", 0, modsOf("attackSpeed" to 0.07)),
        upgrade("uspd", "轻量推进", 0, modsOf("speedPct" to 0.06)),
        upgrade("uarm", "护甲拼接", 0, modsOf("armor" to 1.0)),
        upgrade("urange", "精准瞄准", 0, modsOf("rangePct" to 0.09)),
        upgrade("uluck", "幸运信号", 0, modsOf("luck" to 9.0)),
        upgrade("upick", "牵引力场", 0, modsOf("pickupPct" to 0.2)),
        upgrade("uxp", "战斗分析", 0, modsOf("xpGain" to 0.1)),
        upgrade("ueco", "资源回收", 0, modsOf("economy" to 0.08)),
        upgrade("ucrit", "弱点扫描", 1, modsOf("crit" to 0.07)),
        upgrade("udodge", "相位闪避", 1, modsOf("dodge" to 0.04)),
        upgrade("uregen", "纳米修复", 1, modsOf("regen" to 0.6)),
        upgrade("uvamp", "汲能弹头", 1, modsOf("lifeSteal" to 0.02)),
        upgrade("uharvest", "轨道采集", 1, modsOf("harvesting" to 7.0)),
        upgrade("upierce", "贯穿校准", 1, modsOf("pierce" to 1.0)),
        upgrade("uchain", "电弧分流", 1, modsOf("chain" to 1.0)),
        upgrade("uorbit", "伴飞刀刃", 2, modsOf("orbit" to 1.0)),
        upgrade("ushield", "护盾重启", 2, modsOf("shield" to 1.0)),
        upgrade("uboss", "重型猎杀", 2, modsOf("bossDamage" to 0.18)),
        upgrade("umulti", "并联火控", 2, modsOf("extraProjectiles" to 1.0)),
        upgrade("uexec", "终结演算", 2, modsOf("execute" to 0.05)),
        upgrade("uinterest", "星屑增殖", 2, modsOf("interest" to 0.06))
    )

    val ENEMIES = linkedMapOf(
        "chaser" to EnemyDef("chaser", "追猎者", 18.0, 32.0, 88.0, 9.0, 2.0, "chaser", "#dfb39e"),
        "swarm" to EnemyDef("swarm", "群虫", 11.0, 16.0, 135.0, 6.0, 1.0, "swarm", "#dfb39e"),
        "tank" to EnemyDef("tank", "重壳", 31.0, 160.0, 48.0, 18.0, 5.0, "tank", "#dfb39e"),
        "shooter" to EnemyDef("shooter", "孢子弹手", 20.0, 58.0, 66.0, 9.0, 4.0, "shooter", "#c1b3d2"),
        "charger" to EnemyDef("charger", "突击兽", 23.0, 82.0, 72.0, 16.0, 5.0, "special", "#b93e56"),
        "splitter" to EnemyDef("splitter", "裂殖体", 24.0, 92.0, 78.0, 11.0, 5.0, "chaser", "#e4be82"),
        "bomber" to EnemyDef("bomber", "熔爆囊", 19.0, 48.0, 118.0, 24.0, 4.0, "special", "#e4be82"),
        "support" to EnemyDef("support", "修复祭司", 21.0, 76.0, 62.0, 8.0, 6.0, "shooter", "#7ea396"),
        "sniper" to EnemyDef("sniper", "虚空狙击体", 18.0, 55.0, 56.0, 15.0, 6.0, "shooter", "#c1b3d2"),
        "orbiter" to EnemyDef("orbiter", "环流卫士", 20.0, 68.0, 96.0, 10.0, 5.0, "shooter", "#c2d4e0"),
        "boss1" to EnemyDef("boss1", "星骸督军", 62.0, 1700.0, 66.0, 20.0, 45.0, "boss1", "#d5a7b1"),
        "boss2" to EnemyDef("boss2", "虚空母体", 72.0, 5200.0, 58.0, 26.0, 100.0, "boss2", "#c1b3d2")
    )

    val DIFFICULTIES = listOf(
        Difficulty("story", "轻松", 0.65, 0.45, 0.75, 1.1),
        Difficulty("normal", "标准", 1.10, 0.95, 1.0, 1.05),
        Difficulty("hard", "困难", 1.55, 1.45, 1.3, 1.2)
    )

    val ENEMY_SPRITE = mapOf(
        "chaser" to "chaser", "splitter" to "chaser", "swarm" to "swarm",
        "shooter" to "shooter", "sniper" to "shooter", "orbiter" to "shooter", "support" to "shooter",
        "tank" to "tank", "charger" to "special", "bomber" to "special",
        "boss1" to "boss1", "boss2" to "boss2"
    )

    fun weapon(id: String): WeaponDef = WEAPONS.first { it.id == id }
    fun item(id: String): Item = ITEMS.first { it.id == id }
    fun hero(id: String): Hero = HEROES.first { it.id == id }
    fun enemy(kind: String): EnemyDef = ENEMIES.getValue(kind)
}

/** SVG path data from design/prototype.html (viewBox 0 0 32 32, stroke style). */
val ICON_PATHS: Map<String, String> = mapOf(
    "pistol" to "M4 10h18l4 3v4h-9l-3 9H8l2-9H4z",
    "smg" to "M3 10h22v7h-6v8h-5v-8H9l-2 6H3z",
    "shot" to "M3 11h20M3 17h20M23 8l6-3M23 14h7M23 20l6 3",
    "rail" to "M2 15h28M8 11h12v8H8zM22 11v8",
    "rocket" to "M27 5c-9 1-14 7-16 13l3 3c6-2 12-7 13-16zM11 18l-6 2 4 2 3 4 2-6",
    "flame" to "M16 3c2 7 9 9 9 16a9 9 0 0 1-18 0c0-5 4-7 5-10 1 3 2 4 3 4 2-3 0-7 1-10z",
    "coil" to "M18 3L7 18h8l-2 11 12-16h-8z",
    "staff" to "M6 28L21 11M23 3l2 5 5 2-5 2-2 5-2-5-5-2 5-2z",
    "spear" to "M4 28L22 10M18 6l10-2-2 10z",
    "axe" to "M9 29L22 8M14 6c6-6 15 0 13 9l-8-2z",
    "blade" to "M16 4c10 2 13 10 9 18-1-8-5-11-11-10zM16 28C6 26 3 18 7 10c1 8 5 11 11 10z",
    "saw" to "M16 3l3 6 7-2-2 7 6 3-6 3 2 7-7-2-3 6-3-6-7 2 2-7-6-3 6-3-2-7 7 2zM16 13a3 3 0 1 0 .1 0",
    "gear" to "M16 11a5 5 0 1 0 .1 0M16 3v4M16 25v4M3 16h4M25 16h4M7 7l3 3M22 22l3 3M7 25l3-3M22 10l3-3",
    "pause" to "M11 7v18M21 7v18",
    "lock" to "M8 14h16v13H8zM11 14V9a5 5 0 0 1 10 0v5",
    "gem" to "M16 3l10 13-10 13L6 16z"
)
