package com.starfall.survivor.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.starfall.survivor.core.Data
import com.starfall.survivor.core.Drop
import com.starfall.survivor.core.Enemy
import com.starfall.survivor.core.Game
import com.starfall.survivor.core.Player
import com.starfall.survivor.core.Settings
import com.starfall.survivor.core.rgb
import com.starfall.survivor.ui.Box
import com.starfall.survivor.ui.CanvasKit
import com.starfall.survivor.ui.Layout
import com.starfall.survivor.ui.Theme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Draws the dynamic battlefield inside the arena; all coordinates handed in are virtual design units. */
class WorldRenderer(private val sprites: SpriteBank) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val arcStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val haloShaders = HashMap<String, Shader>()
    private val tmpPath = Path()
    private val tmpRect = RectF()
    private val pts = ArrayList<Pair<Double, Double>>()

    private fun grade(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    private fun enemyTint(e: Enemy): Int = rgb(Data.enemy(e.kind).tintHex)

    private fun enemySprite(e: Enemy): String = Data.ENEMY_SPRITE[e.kind] ?: "chaser"

    private fun enemyDrawWidthWorld(e: Enemy): Double = when {
        e.boss -> e.r * 4.35
        e.mini -> e.r * 4.6
        e.kind == "swarm" -> e.r * 2.47
        e.kind == "tank" -> e.r * 2.6
        else -> e.r * 2.73
    }

    fun draw(c: Canvas, kit: CanvasKit, L: Layout, g: Game, t: Double, settings: Settings) {
        val s = L.s.toDouble()
        c.save()
        c.clipRect(L.field.x, L.field.y, L.field.right, L.field.bottom)
        kit.rect(L.field.x, L.field.y, L.field.w, L.field.h, Theme.FIELD)

        // grid
        val gridColor = Theme.withAlpha(Theme.LINE, 52)
        var gx = 160.0
        while (gx < Data.WORLD_W) {
            val x = L.worldX(gx)
            kit.line(x, L.field.y, x, L.field.bottom, gridColor, 1f)
            gx += 160.0
        }
        var gy = 150.0
        while (gy < Data.WORLD_H) {
            val y = L.worldY(gy)
            kit.line(L.field.x, y, L.field.right, y, gridColor, 1f)
            gy += 150.0
        }
        kit.strokeRect(L.field.x, L.field.y, L.field.w, L.field.h, Theme.withAlpha(Theme.LINE, 210), 2f)

        val p = g.p
        val run = g.run
        if (p != null && run != null) {
            drawDrops(c, kit, L, g, t)
            drawEffects(c, kit, L, g, t)
            drawEnemies(c, kit, L, g, p, t)
            drawPlayer(c, kit, L, g, p, t, settings)
            drawEnemyBullets(c, kit, L, g)
            drawBullets(c, kit, L, g)
            drawBeams(c, L, g)
            drawParticles(c, L, g)
            drawTexts(c, kit, L, g)
        }
        c.restore()
    }

    // ---------------- drops ----------------
    private fun drawDrops(c: Canvas, kit: CanvasKit, L: Layout, g: Game, t: Double) {
        val s = L.s
        for (d in g.drops) {
            val x = L.worldX(d.x)
            val y = L.worldY(d.y)
            val r = max(4.2f, d.r.toFloat() * s * 1.85f)
            when (d.type) {
                "shard" -> {
                    val pulse = 0.86f + 0.14f * sin((t * 3.4 + (d.x + d.y) * 0.02).toFloat())
                    val rr = r * pulse
                    tmpPath.reset()
                    tmpPath.moveTo(x, y - rr)
                    tmpPath.lineTo(x + rr * 0.72f, y)
                    tmpPath.lineTo(x, y + rr)
                    tmpPath.lineTo(x - rr * 0.72f, y)
                    tmpPath.close()
                    fill.color = Theme.STARDUST
                    fill.alpha = 255
                    c.drawPath(tmpPath, fill)
                    fill.color = 0xFFFFE9AE.toInt()
                    fill.alpha = 150
                    c.drawPath(tmpPath, fill)
                    fill.color = 0xFFFFF7DC.toInt()
                    fill.alpha = 200
                    c.drawCircle(x - rr * 0.1f, y - rr * 0.25f, rr * 0.22f, fill)
                }
                "heal" -> {
                    kit.circle(x, y, r * 1.15f, Theme.withAlpha(Theme.OK, 50))
                    kit.circle(x, y, r, Theme.OK)
                    kit.rect(x - r * 0.65f, y - r * 0.2f, r * 1.3f, r * 0.4f, rgb("#06210F"))
                    kit.rect(x - r * 0.2f, y - r * 0.65f, r * 0.4f, r * 1.3f, rgb("#06210F"))
                }
                else -> {
                    val rr = r * 1.25f
                    kit.panel(x - rr, y - rr, rr * 2, rr * 2, rr * 0.45f, Theme.STARDUST, rgb("#7A5A12"), 1.5f)
                    kit.rect(x - rr * 0.78f, y - rr * 0.18f, rr * 1.56f, rr * 0.36f, rgb("#7A5A12"))
                    kit.circle(x, y - rr * 0.36f, rr * 0.24f, rgb("#7A5A12"))
                    kit.circle(x, y - rr * 0.36f, rr * 0.11f, Theme.STARDUST)
                }
            }
        }
    }

    // ---------------- effects ----------------
    private fun drawEffects(c: Canvas, kit: CanvasKit, L: Layout, g: Game, t: Double) {
        val s = L.s
        for (e in g.effects) {
            val k = (1.0 - e.life / max(1e-5, e.max)).coerceIn(0.0, 1.0)
            val x = L.worldX(e.x)
            val y = L.worldY(e.y)
            when (e.kind) {
                "ring" -> {
                    val ease = 1 - (1 - k) * (1 - k)
                    val rad = (e.r + (e.maxR - e.r) * ease) * s
                    val a = ((1 - k) * 210).toInt()
                    stroke.color = grade(e.color, a)
                    stroke.strokeWidth = 2f
                    stroke.pathEffect = null
                    c.drawCircle(x, y, max(1f, rad.toFloat()), stroke)
                }
                "arc" -> {
                    val rad = (e.r * s).toFloat()
                    val sweep = Math.toDegrees(e.arc).toFloat()
                    val start = Math.toDegrees(e.angle - e.arc / 2).toFloat()
                    tmpRect.set(x - rad, y - rad, x + rad, y + rad)
                    arcPaint.color = grade(e.color, ((1 - k) * 120).toInt())
                    c.drawArc(tmpRect, start, sweep, true, arcPaint)
                    arcStroke.color = grade(e.color, ((1 - k) * 235).toInt())
                    arcStroke.strokeWidth = 2f
                    c.drawArc(tmpRect, start, sweep, false, arcStroke)
                    // inner highlight arc
                    val r2 = rad * 0.72f
                    tmpRect.set(x - r2, y - r2, x + r2, y + r2)
                    arcStroke.color = grade(0xFFFFFFFF.toInt(), ((1 - k) * 90).toInt())
                    arcStroke.strokeWidth = 1.2f
                    c.drawArc(tmpRect, start + sweep * 0.18f, sweep * 0.64f, false, arcStroke)
                }
                "heal" -> {
                    val a = ((1 - k) * 230).toInt()
                    for (i in 0 until 4) {
                        val ang = i * 1.5708 + k * 2.0
                        val rr = 4f + k.toFloat() * 12f
                        kit.line(x + cos(ang).toFloat() * rr - 2.5f, y - k.toFloat() * 16f + sin(ang).toFloat() * rr,
                            x + cos(ang).toFloat() * rr + 2.5f, y - k.toFloat() * 16f + sin(ang).toFloat() * rr, grade(Theme.OK, a), 1.8f)
                    }
                }
            }
        }
    }

    // ---------------- enemies ----------------
    private fun drawEnemies(c: Canvas, kit: CanvasKit, L: Layout, g: Game, p: Player, t: Double) {
        val s = L.s
        for (e in g.enemies) {
            if (e.dead) continue
            val x = L.worldX(e.x)
            val y = L.worldY(e.y)
            val w = enemyDrawWidthWorld(e).toFloat() * s
            val rot = Math.toDegrees(e.angle).toFloat() + 90f
            val cx = (p.x - e.x)
            val cy = (p.y - e.y)
            val distToPlayer = hypot(cx, cy)
            val drawAng = if (e.kind == "charger" && e.mode == "charge") Math.toDegrees(atan2(e.vy, e.vx)).toFloat() + 90f else rot

            // charger telegraph: warning line
            if (e.kind == "charger" && e.mode == "chargeTell") {
                val lx = e.vx * 260.0
                val ly = e.vy * 260.0
                val blink = 0.35 + 0.35 * sin(t * 22.0)
                kit.line(x, y, L.worldX(e.x + lx), L.worldY(e.y + ly), Theme.withAlpha(Theme.HIT, (blink * 255).toInt()), 2.5f, true)
            }
            if (e.kind == "bomber" && e.mode == "boomTell") {
                val rr = (110.0 * s * (1.0 - (e.modeTime / 0.65) * 0.55)).toFloat()
                kit.circle(x, y, rr, Theme.withAlpha(Theme.STARDUST, 40))
                kit.circle(x, y, rr, Theme.withAlpha(Theme.STARDUST, 200), true, 2f)
                kit.circle(x, y, 110f * s, Theme.withAlpha(Theme.HIT, 110), true, 1.2f)
            }
            // spawning telegraph (first frames of life: hitFlash not used; check special)
            if (e.elite != null) {
                val auraR = w * 0.52f + 2f
                val auraColor = if (e.elite == "frenzied") Theme.HIT else Theme.STARDUST
                kit.circle(x, y, auraR, Theme.withAlpha(auraColor, 140 + (sin(t * 6.0).toFloat() * 50).toInt()), true, 1.8f)
            }
            if (e.mini) {
                kit.circle(x, y, w * 0.5f + 3f, Theme.withAlpha(Theme.STARDUST, 170), true, 1.6f)
            }
            if (e.boss) {
                // ground halo
                kit.circle(x, y, w * 0.46f, Theme.withAlpha(e.color, 34))
                if (e.mode == "tell") {
                    val a = (0.4 + 0.5 * sin(t * 20.0)).toFloat()
                    kit.line(x, y, L.worldX(e.x + cx / max(1.0, distToPlayer) * 420.0), L.worldY(e.y + cy / max(1.0, distToPlayer) * 420.0),
                        Theme.withAlpha(Theme.HIT, (a * 255).toInt()), 3f, true)
                }
            }
            sprites.draw(c, enemySprite(e), x, y, w, drawAng, 255, e.hitFlash > 0, enemyTint(e))
            if (e.burnTime > 0) {
                kit.circle(x, y, w * 0.3f + 1.5f, Theme.withAlpha(rgb("#ff9640"), 110), true, 1.5f)
            }
            // elite/boss armoured marker
            if (e.elite == "armored") {
                kit.circle(x, y, w * 0.22f, Theme.withAlpha(Theme.STARDUST, 220), true, 2f)
            }
            // hp bar for non-boss damaged enemies
            if (!e.boss && e.hp < e.maxHp) {
                val bw = if (e.mini) 44f else max(22f, (e.r * 1.9 * s).toFloat())
                val bh = if (e.mini) 5f else 3.5f
                val bx = x - bw / 2f
                val by = y - w * 0.5f - 5f
                kit.rect(bx - 1f, by - 1f, bw + 2f, bh + 2f, Theme.withAlpha(Theme.BTN_DARK, 220))
                val frac = (e.hp / e.maxHp).coerceIn(0.0, 1.0).toFloat()
                kit.rect(bx, by, bw * frac, bh, if (e.mini) Theme.STARDUST else Theme.HIT)
            }
        }
    }

    // ---------------- player ----------------
    private fun drawPlayer(c: Canvas, kit: CanvasKit, L: Layout, g: Game, p: Player, t: Double, settings: Settings) {
        val s = L.s
        val x = L.worldX(p.x)
        val y = L.worldY(p.y)
        val hero = Data.hero(p.heroId)
        val tint = rgb(hero.tintHex)
        val lowFx = settings.fx == "low"

        // halo
        if (!lowFx) {
            val shader = haloShaders.getOrPut(hero.tintHex) {
                RadialGradient(0f, 0f, 30f,
                    intArrayOf(Theme.withAlpha(tint, 90), Theme.withAlpha(tint, 30), Theme.withAlpha(tint, 0)),
                    floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            }
            fill.shader = shader
            fill.alpha = 255
            c.save()
            c.translate(x, y)
            c.drawCircle(0f, 0f, 30f, fill)
            c.restore()
            fill.shader = null
        }
        // hero locating ring at feet
        val ringR = (p.r * 1.55 * s).toFloat()
        kit.circle(x, y + 1.5f, ringR, Theme.withAlpha(tint, 190), true, 1.6f)
        kit.circle(x, y + 1.5f, ringR * 0.8f, Theme.withAlpha(tint, 70), true, 1f)

        val rot = if (p.lastAim != 0.0) Math.toDegrees(p.lastAim).toFloat() + 90f else 0f
        val w = (p.r * 1.95 * s).toFloat()
        val alpha = if (p.invuln > 0 && p.hp > 0 && ((t * 18).toInt() % 2 == 0)) 150 else 255
        sprites.draw(c, "player", x, y, w, rot, alpha, false, tint)

        if (p.shield > 0) {
            val pulse = 1f + 0.05f * sin(t * 4.0).toFloat()
            kit.circle(x, y, ringR * 1.42f * pulse, Theme.withAlpha(Theme.SIGNAL, 160), true, 1.6f)
            kit.circle(x, y, ringR * 1.42f * pulse, Theme.withAlpha(Theme.SIGNAL, 28))
        }

        // orbit weapons
        for (wp in p.weapons) {
            val def = Data.weapon(wp.id)
            if (def.type != "orbit") continue
            val st = g.weaponStats(wp)
            val count = max(1, st.count)
            for (n in 0 until count) {
                val a = wp.angle + n.toDouble() / count * g.TAU
                val ox = L.worldX(p.x + cos(a) * st.range)
                val oy = L.worldY(p.y + sin(a) * st.range)
                val size = max(9f, 20f * s)
                val col = st.color
                c.save()
                c.translate(ox, oy)
                c.rotate((Math.toDegrees(a) + t * 360.0).toFloat())
                if (def.icon == "saw") {
                    tmpPath.reset()
                    for (i in 0 until 8) {
                        val ang = i * PI / 4.0
                        val rr = if (i % 2 == 0) size * 0.62f else size * 0.36f
                        val px = cos(ang).toFloat() * rr
                        val py = sin(ang).toFloat() * rr
                        if (i == 0) tmpPath.moveTo(px, py) else tmpPath.lineTo(px, py)
                    }
                    tmpPath.close()
                    fill.color = col; fill.alpha = 235
                    c.drawPath(tmpPath, fill)
                    kit.circle(0f, 0f, size * 0.16f, Theme.withAlpha(Theme.BTN_DARK, 200))
                } else {
                    tmpPath.reset()
                    tmpPath.moveTo(size * 0.6f, 0f)
                    tmpPath.quadTo(0f, -size * 0.5f, -size * 0.5f, 0f)
                    tmpPath.quadTo(0f, size * 0.5f, size * 0.6f, 0f)
                    fill.color = col; fill.alpha = 235
                    c.drawPath(tmpPath, fill)
                }
                c.restore()
            }
        }
    }

    // ---------------- bullets ----------------
    private fun drawEnemyBullets(c: Canvas, kit: CanvasKit, L: Layout, g: Game) {
        val s = L.s
        for (b in g.enemyBullets) {
            val x = L.worldX(b.x)
            val y = L.worldY(b.y)
            val r = max(3.1f, b.r.toFloat() * s * 1.15f)
            kit.circle(x, y, r + 1.6f, 0xFF241531.toInt())
            kit.circle(x, y, r, Theme.HIT)
            kit.circle(x - r * 0.15f, y - r * 0.15f, r * 0.42f, 0xFFFFE3E6.toInt())
        }
    }

    private fun drawBullets(c: Canvas, kit: CanvasKit, L: Layout, g: Game) {
        val s = L.s
        for (b in g.bullets) {
            val x = L.worldX(b.x)
            val y = L.worldY(b.y)
            val r = max(2.3f, b.r.toFloat() * s * 1.35f)
            val col = b.color
            kit.circle(x, y, r * 2.3f, Theme.withAlpha(col, 46))
            kit.circle(x, y, r, col)
            kit.circle(x, y, r * 0.48f, Theme.withAlpha(0xFFFFFFFF.toInt(), 220))
        }
    }

    private fun drawBeams(c: Canvas, L: Layout, g: Game) {
        for (b in g.beams) {
            if (b.points.size < 2) continue
            val a = (b.life / max(1e-5, b.max)).coerceIn(0.0, 1.0)
            for (pass in 0 until 3) {
                stroke.pathEffect = null
                stroke.color = when (pass) {
                    0 -> grade(b.color, (a * 70).toInt())
                    1 -> grade(b.color, (a * 170).toInt())
                    else -> grade(0xFFFFFFFF.toInt(), (a * 230).toInt())
                }
                stroke.strokeWidth = when (pass) { 0 -> 6f; 1 -> 3.2f; else -> 1.3f }
                var first = true
                for ((px, py) in b.points) {
                    val vx = L.worldX(px); val vy = L.worldY(py)
                    if (first) { tmpPath.reset(); tmpPath.moveTo(vx, vy); first = false } else tmpPath.lineTo(vx, vy)
                }
                c.drawPath(tmpPath, stroke)
            }
        }
    }

    private fun drawParticles(c: Canvas, L: Layout, g: Game) {
        val s = L.s
        for (pt in g.particles) {
            val a = (pt.life / max(1e-5, pt.max)).coerceIn(0.0, 1.0).toFloat()
            val x = L.worldX(pt.x)
            val y = L.worldY(pt.y)
            val sz = max(1.6f, pt.size.toFloat() * s * 1.15f)
            fill.color = pt.color
            fill.alpha = (a * 255).toInt()
            c.save()
            c.translate(x, y)
            c.rotate(Math.toDegrees(pt.rot).toFloat())
            c.drawRect(-sz / 1.4f, -sz / 1.4f, sz / 1.4f, sz / 1.4f, fill)
            c.restore()
        }
        fill.alpha = 255
    }

    private fun drawTexts(c: Canvas, kit: CanvasKit, L: Layout, g: Game) {
        val s = L.s
        for (t in g.texts) {
            val k = 1.0 - t.life / max(1e-5, t.max)
            val a = if (t.life < t.max * 0.3) ((t.life / (t.max * 0.3)) * 255).toInt() else 255
            val size = t.size * s * 1.45f * (if (t.pop && k < 0.25) (1f + (0.25 - k) * 2.2).toFloat() else 1f)
            val sx = L.worldX(t.x)
            val sy = L.worldY(t.y) - 4f
            // outline
            kit.text(t.text, sx + 0.7f, sy + 0.7f, size, Theme.withAlpha(Theme.BTN_DARK, a), true, Theme.CENTER, a)
            kit.text(t.text, sx, sy, size, t.color, true, Theme.CENTER, a)
        }
    }

    // ---------------- boss bar ----------------
    fun drawBossBar(c: Canvas, kit: CanvasKit, L: Layout, g: Game) {
        val b = g.boss ?: return
        if (b.dead) return
        val box = L.bossBar
        kit.panel(box.x - 8f, box.y - 2f, box.w + 16f, 34f, 6f, Theme.withAlpha(Theme.BTN_DARK, 190), Theme.withAlpha(Theme.LINE, 220), 1f)
        kit.text(Data.enemy(b.kind).name + if (b.phase == 2) " · 二阶段" else "", box.x, box.y + 10.5f, 10f, Theme.INK, true)
        kit.text("${max(0.0, b.hp).roundToInt()} / ${b.maxHp.roundToInt()}", box.right, box.y + 10.5f, 9f, Theme.INK_DIM, num = true, align = Theme.RIGHT)
        val by = box.y + 15f
        kit.rect(box.x, by, box.w, 10f, Theme.withAlpha(Theme.HULL, 255))
        val frac = (b.hp / b.maxHp).coerceIn(0.0, 1.0).toFloat()
        val barColor = if (b.phase == 2) Theme.HIT else Theme.STARDUST
        kit.rect(box.x, by, box.w * frac, 10f, barColor)
        kit.rect(box.x + box.w * 0.5f - 0.75f, by - 1f, 1.5f, 12f, Theme.INK)
        kit.strokeRect(box.x, by, box.w, 10f, Theme.withAlpha(Theme.INK, 90), 0.8f)
    }
}
