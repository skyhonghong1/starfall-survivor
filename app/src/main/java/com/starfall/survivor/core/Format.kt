package com.starfall.survivor.core

import kotlin.math.roundToInt

fun roundToIntSafe(v: Double): Int = v.roundToInt()

/** Compact stat summary for a weapon offer at a given tier (shop card). */
fun weaponSummary(def: WeaponDef, tier: Int): String {
    val t = tier.coerceIn(0, 3)
    val dmg = def.damage * TIER_MULT_DMG[t]
    val parts = ArrayList<String>()
    parts.add("伤害 ${dmg.roundToInt()}")
    when {
        def.pellets > 1 -> parts.add("弹丸 ${def.pellets}")
        def.pierce > 0 -> parts.add("穿透 ${def.pierce}")
        def.aoe > 0 -> parts.add("爆炸")
        def.chain > 0 -> parts.add("连锁 ${def.chain + t}")
        def.homing -> parts.add("追踪")
        def.count > 0 -> parts.add("环绕 ${def.count + t}")
        def.burn > 0 -> parts.add("灼烧")
        def.arc > 0 -> parts.add("扇形")
    }
    return parts.joinToString("　")
}
