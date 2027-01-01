package com.starfall.survivor.ui

import android.graphics.Canvas
import com.starfall.survivor.GameView
import com.starfall.survivor.core.Data
import com.starfall.survivor.core.GainInfo
import com.starfall.survivor.core.RARITY_NAMES
import com.starfall.survivor.core.ROMAN
import com.starfall.survivor.core.Screen
import com.starfall.survivor.core.TIER_MULT_DMG
import com.starfall.survivor.core.Weapon
import com.starfall.survivor.core.WeaponDef
import com.starfall.survivor.core.roundToIntSafe
import com.starfall.survivor.core.weaponSummary
import com.starfall.survivor.render.WorldRenderer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

/** Custom-drawn UI in virtual design units (screen height = 390). Shapes use "cut corner" crystal style. */
class UiDraw(private val gv: GameView) {
    companion object {
        const val ST_GOLD = 0
        const val ST_SIGNAL = 1
        const val ST_DARK = 2
        const val ST_DANGER = 3
        const val ST_OK = 4
        const val ST_GREY = 5
    }

    private fun lighten(color: Int, add: Int): Int {
        val a = (color ushr 24) and 0xFF
        val r = min(255, ((color shr 16) and 0xFF) + add)
        val g = min(255, ((color shr 8) and 0xFF) + add)
        val b = min(255, (color and 0xFF) + add)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    // ---------- shared widgets ----------
    private fun styleColors(style: Int): Triple<Int, Int, Int> = when (style) {
        ST_GOLD -> Triple(Theme.STARDUST, Theme.ON_STARDUST, 0)
        ST_SIGNAL -> Triple(Theme.SIGNAL, Theme.ON_SIGNAL, 0)
        ST_DANGER -> Triple(Theme.DANGER_FILL, Theme.ON_DANGER, Theme.withAlpha(Theme.HIT, 170))
        ST_OK -> Triple(Theme.OK, 0xFF06210F.toInt(), 0)
        ST_GREY -> Triple(Theme.HULL_RAISED, Theme.INK_DIM, Theme.withAlpha(Theme.LINE, 160))
        else -> Triple(Theme.BTN_DARK, Theme.INK, Theme.withAlpha(Theme.LINE, 230))
    }

    fun button(
        kit: CanvasKit, box: Box, label: String, style: Int, id: String? = null,
        enabled: Boolean = true, iconKey: String? = null, fontSize: Float = 15f,
        cut: Float = 9f, subLabel: String? = null, iconSize: Float = 18f,
        borderOverride: Int? = null, textOverride: Int? = null
    ) {
        val pressed = id != null && gv.pressedControl == id && gv.uiId != -1
        val dy = if (pressed) 2f else 0f
        val (fill, text, border) = styleColors(style)
        val f = if (pressed) lighten(fill, 22) else fill
        val bc = borderOverride ?: border
        val b = Box(box.x, box.y + dy, box.w, box.h)
        kit.panel(b.x, b.y, b.w, b.h, cut, f, bc, 1.2f)
        val tc = textOverride ?: text
        if (subLabel != null) {
            val tw = kit.textWidth(label, fontSize, true)
            var tx = b.cx
            if (iconKey != null) {
                val total = iconSize + 7f + tw
                kit.icon(iconKey, b.cx - total / 2f + iconSize / 2f, b.cy - 2f, iconSize, tc)
                tx = b.cx - total / 2f + iconSize + 7f + tw / 2f
            }
            kit.text(label, tx, b.cy + fontSize * 0.30f - 5f, fontSize, tc, true, Theme.CENTER)
            kit.text(subLabel, b.cx, b.cy + 15f, 10.5f, Theme.withAlpha(tc, 190), false, Theme.CENTER)
        } else if (iconKey != null) {
            val tw = kit.textWidth(label, fontSize, true)
            val total = iconSize + 6f + tw
            val sx = b.cx - total / 2f
            kit.icon(iconKey, sx + iconSize / 2f, b.cy, iconSize, tc)
            kit.text(label, sx + iconSize + 6f, b.cy + fontSize * 0.36f, fontSize, tc, true)
        } else {
            kit.text(label, b.cx, b.cy + fontSize * 0.36f, fontSize, tc, true, Theme.CENTER)
        }
    }

    private fun toggle(kit: CanvasKit, box: Box, on: Boolean, label: String, id: String, font: Float = 12.5f, cut: Float = 7f) {
        button(kit, box, label, if (on) ST_SIGNAL else ST_DARK, id, fontSize = font, cut = cut, textOverride = if (on) null else Theme.INK_DIM)
    }

    private fun wrap(kit: CanvasKit, text: String, maxWidth: Float, size: Float, bold: Boolean = false): List<String> {
        val out = ArrayList<String>()
        for (para in text.split("\n")) {
            var line = StringBuilder()
            for (ch in para) {
                val test = line.toString() + ch
                if (kit.textWidth(test, size, bold) > maxWidth && line.isNotEmpty()) {
                    out.add(line.toString())
                    line = StringBuilder().append(ch)
                } else {
                    line.append(ch)
                }
            }
            out.add(line.toString())
        }
        return out
    }

    private fun statColor(level: Int): Int = when (level) {
        2 -> Theme.STARDUST
        1 -> Theme.HIT
        -1 -> Theme.OK
        else -> Theme.INK
    }

    private data class StatItem(val header: String?, val row: com.starfall.survivor.core.Game.StatRow?)

    private fun buildStatItems(rows: List<com.starfall.survivor.core.Game.StatRow>): List<StatItem> {
        val out = ArrayList<StatItem>()
        var lastGroup = ""
        for (r in rows) {
            if (r.group != lastGroup) {
                lastGroup = r.group
                out.add(StatItem(r.group, null))
            }
            out.add(StatItem(null, r))
        }
        return out
    }

    /** Draws a single stat row: label left, value right, optional suffix right aligned. */
    private fun statRow(kit: CanvasKit, x: Float, y: Float, w: Float, r: com.starfall.survivor.core.Game.StatRow, size: Float) {
        val suffixSize = size - 1.6f
        var sw = 0f
        if (r.suffix.isNotEmpty() && !r.capped) {
            sw = kit.textWidth(r.suffix, suffixSize)
            kit.text(r.suffix, x + w, y + (size - suffixSize) * 0.6f, suffixSize, Theme.INK_DIM, false, Theme.RIGHT)
        } else if (r.capped) {
            val cap = "（已达上限）"
            sw = kit.textWidth(cap, suffixSize)
            kit.text(cap, x + w, y + (size - suffixSize) * 0.6f, suffixSize, Theme.STARDUST, false, Theme.RIGHT)
        }
        val vw = kit.textWidth(r.value, size, num = true)
        kit.text(r.value, x + w - sw - 1f, y, size, statColor(r.level), true, Theme.RIGHT, num = true)
        kit.text(r.label, x, y, size, Theme.INK_DIM)
    }

    /** Returns the y after drawing the items within [limitY]; rows that overflow are skipped. */
    private fun statColumn(kit: CanvasKit, x: Float, y0: Float, w: Float, items: List<StatItem>, rowH: Float, font: Float, limitY: Float): Float {
        var y = y0 + font
        for (it in items) {
            if (it.header != null) {
                y += 4f
                if (y > limitY) break
                kit.text(it.header + " ·", x, y, font - 0.6f, Theme.withAlpha(Theme.INK_DIM, 170), true)
                y += rowH
            } else if (it.row != null) {
                if (y > limitY) break
                statRow(kit, x, y, w, it.row, font)
                y += rowH
            }
        }
        return y
    }

    private fun drawStars(kit: CanvasKit, t: Double) {
        val vw = gv.vw
        for (i in 0 until 46) {
            val x = ((i * 197) % 844) * (vw / 844f)
            val y = ((i * 131 + i * i * 7) % 390).toFloat()
            val z = if (i % 9 == 0) 3f else 2f
            val tw = 0.85 + 0.15 * sin(t * 1.3 + i * 0.7)
            val a = ((0.25 + (i % 4) * 0.14) * tw * 255).toInt().coerceIn(0, 255)
            val c = Theme.withAlpha(0xFF8C86C9.toInt(), a)
            val path = android.graphics.Path()
            path.moveTo(x, y - z)
            path.lineTo(x + z * 0.75f, y)
            path.lineTo(x, y + z)
            path.lineTo(x - z * 0.75f, y)
            path.close()
            kit.path(path, c)
        }
    }

    private fun fmtTime(sec: Double): String {
        val total = sec.toInt().coerceAtLeast(0)
        return "%d:%02d".format(total / 60, total % 60)
    }

    private fun drawSlot(kit: CanvasKit, box: Box, w: Weapon, size: Float, id: String?, mergeGlow: Boolean = false) {
        val def = Data.weapon(w.id)
        val rc = Theme.RARITY[w.tier.coerceIn(0, 3)]
        val pressed = id != null && gv.pressedControl == id && gv.uiId != -1
        val dy = if (pressed) 1.5f else 0f
        kit.fillCut(box.x, box.y + dy, box.w, box.h, 6f, if (pressed) Theme.HULL_RAISED else Theme.HULL)
        kit.rect(box.x, box.bottom - 2f + dy, box.w, 2f, rc)
        if (mergeGlow) {
            val p = kit.cutPath(box.x - 1.5f, box.y - 1.5f + dy, box.w + 3f, box.h + 3f, 6f)
            kit.path(p, Theme.OK, fillPath = false, strokeWidth = 1.8f)
        }
        kit.icon(def.icon, box.cx, box.cy - 1f + dy, size * 0.62f, Theme.INK)
        kit.text(ROMAN[w.tier.coerceIn(0, 3)], box.right - 3f, box.bottom - 2f + dy, size * 0.26f, rc, true, Theme.RIGHT, num = true)
        // cooldown mask (bottom-up cooldown? spec: 自下而上的暗色遮罩)
        val st = gv.engine.weaponStats(w)
        if (st.type != "orbit" && st.cooldown > 0) {
            val frac = (w.cooldown / st.cooldown).coerceIn(0.0, 1.0).toFloat()
            if (frac > 0.02f) {
                kit.clipCut(box.x, box.y + dy, box.w, box.h, 6f)
                kit.rect(box.x, box.y + dy + box.h * (1f - frac), box.w, box.h * frac, Theme.withAlpha(Theme.BTN_DARK, 150))
                kit.c.restore()
            }
        }
    }

    // ---------- entry ----------
    fun draw(c: Canvas, now: Long) {
        val kit = CanvasKit(c)
        val L = gv.L
        val g = gv.engine
        val t = (now - gv.bootMs) / 1000.0
        when (g.state) {
            Screen.MENU -> drawMenu(kit, L, now, t)
            Screen.SELECT -> drawSelect(kit, L, now, t)
            Screen.PLAYING -> {
                drawWorld(c, kit, L, g, t, now)
                drawHud(c, kit, L, now, t)
            }
            Screen.LEVELUP -> {
                drawWorld(c, kit, L, g, t, now)
                drawLevelUp(c, kit, L, now, t)
            }
            Screen.SHOP -> drawShop(kit, L, now, t)
            Screen.PAUSED -> {
                drawWorld(c, kit, L, g, t, now)
                kit.rect(0f, 0f, L.vw, 390f, Theme.withAlpha(Theme.VOID, 196))
                drawPause(kit, L, now, t)
            }
            Screen.RESULT -> drawResult(kit, L, now, t)
        }
        // screen fade-in
        if (g.state != Screen.PLAYING && !g.lowFx) {
            val age = now - gv.stateEnteredAt
            if (age in 0 until 180) {
                val a = ((1f - age / 180f) * 255f).toInt().coerceIn(0, 255)
                kit.rect(0f, 0f, L.vw, 390f, Theme.withAlpha(Theme.VOID, a))
            }
        }
        // gain banner on top of level-up
        val gb = gv.gainBanner
        if (gb != null && g.state == Screen.LEVELUP) drawGainBanner(kit, L, gb, now)
        // overlays
        for (ov in gv.overlays) drawOverlay(kit, L, ov, now, t)
        drawToasts(kit, L, now)
    }

    private fun drawWorld(c: Canvas, kit: CanvasKit, L: Layout, g: com.starfall.survivor.core.Game, t: Double, now: Long) {
        c.save()
        val shake = g.shake
        if (shake > 0.05 && g.settings.shake && !g.lowFx) {
            val dx = (sin(t * 61.0) * shake * 0.55).toFloat()
            val dy = (cos(t * 53.0) * shake * 0.45).toFloat()
            c.translate(dx, dy)
        }
        // outside field fill = void
        kit.rect(-20f, -20f, L.vw + 40f, 430f, Theme.VOID)
        gv.worldRenderer.draw(c, kit, L, g, t, g.settings)
        gv.worldRenderer.drawBossBar(c, kit, L, g)
        c.restore()
    }

    // ---------- menu ----------
    private fun drawMenu(kit: CanvasKit, L: Layout, now: Long, t: Double) {
        val g = gv.engine
        kit.rect(0f, 0f, L.vw, 390f, Theme.VOID)
        drawStars(kit, t)
        val titleSize = 48f
        kit.text("星屑", 64f, 44f + 42f, titleSize, Theme.INK, true)
        kit.text("幸存者", 64f, 44f + 42f + 52f, titleSize, Theme.INK, true)
        kit.text("走位、收集、构筑。撑过 20 波。", 64f, 160f, 13f, Theme.INK_DIM)
        button(kit, L.startBtn, "开始战斗", ST_GOLD, "menu.start", fontSize = 18f)
        button(kit, L.menuSettingsBtn, "设置", ST_DARK, "menu.settings", iconKey = "gear", fontSize = 15f, iconSize = 20f)
        val best = g.best
        val bestText = when {
            best.wave <= 0 -> "最佳：尚未出战"
            best.win -> "最佳：第 ${best.wave} 波 · ${best.kills} 击杀 · 已通关"
            else -> "最佳：第 ${best.wave} 波 · ${best.kills} 击杀"
        }
        kit.text(bestText, 64f, 360f, 12f, Theme.INK_DIM)
        kit.text("v${Data.VERSION}", L.vw - 24f, 374f, 13f, Theme.INK_DIM, false, Theme.RIGHT, num = true)

        val hero = Data.HEROES[g.selectedHero.coerceIn(0, Data.HEROES.size - 1)]
        val tint = com.starfall.survivor.core.rgb(hero.tintHex)
        val cx = L.vw - 84f - 115f
        val cy = 64f + 115f
        kit.c.save()
        kit.c.translate(cx, cy)
        kit.c.rotate(45f)
        kit.c.scale(0.82f, 0.82f)
        kit.strokeRect(-115f, -115f, 230f, 230f, Theme.withAlpha(Theme.LINE, 230), 1.4f)
        kit.c.restore()
        kit.circle(cx, cy, 88f, Theme.withAlpha(tint, 16))
        val bob = sin(t * 1.4).toFloat() * 4f
        gv.sprites.draw(kit.c, "player", cx, cy + bob, 220f, 0f, 255, false, tint)
    }

    // ---------- select ----------
    private fun drawSelect(kit: CanvasKit, L: Layout, now: Long, t: Double) {
        val g = gv.engine
        val vw = L.vw
        kit.rect(0f, 0f, vw, 390f, Theme.VOID)
        drawStars(kit, t)
        button(kit, L.backBtn, "返回", ST_DARK, "select.back", fontSize = 13f, cut = 7f)
        kit.text("选择英雄", 108f, 41f, 22f, Theme.INK, true)
        for (i in Data.HEROES.indices) {
            val hero = Data.HEROES[i]
            val box = L.heroCard(i)
            val selected = i == g.selectedHero
            val pressed = gv.pressedControl == "select.hero.$i" && gv.uiId != -1
            val dy = if (pressed) 2f else 0f
            val tint = com.starfall.survivor.core.rgb(hero.tintHex)
            kit.panel(box.x, box.y + dy, box.w, box.h, 10f,
                if (selected) lighten(Theme.HULL_RAISED, 6) else (if (pressed) Theme.HULL_RAISED else Theme.HULL),
                if (selected) Theme.withAlpha(Theme.SIGNAL, 200) else Theme.withAlpha(Theme.LINE, 160), if (selected) 1.6f else 1f)
            if (selected) kit.rect(box.x + 1f, box.bottom - 5f + dy, box.w - 2f, 4f, tint)
            kit.circle(box.cx, box.y + 48f + dy, 40f, Theme.withAlpha(tint, 22))
            gv.sprites.draw(kit.c, "player", box.cx, box.y + 48f + dy, 74f, 0f, 255, false, tint)
            kit.text(hero.name, box.cx, box.y + 112f + dy, 14f, if (selected) Theme.INK else Theme.INK_DIM, true, Theme.CENTER)
            kit.text(Data.weapon(hero.weapon).name, box.cx, box.y + 129f + dy, 9.5f, Theme.withAlpha(Theme.INK_DIM, 190), false, Theme.CENTER)
        }
        // right panel
        val hero = Data.HEROES[g.selectedHero.coerceIn(0, Data.HEROES.size - 1)]
        val tint = com.starfall.survivor.core.rgb(hero.tintHex)
        val p = L.selPanel
        kit.panel(p.x, p.y, p.w, p.h, 10f, Theme.HULL, Theme.withAlpha(Theme.LINE, 200), 1.2f)
        gv.sprites.draw(kit.c, "player", p.x + 16f + 37f, p.y + 16f + 37f, 76f, 0f, 255, false, tint)
        kit.text(hero.name, p.x + 102f, p.y + 42f, 22f, tint, true)
        val wdef = Data.weapon(hero.weapon)
        kit.icon(wdef.icon, p.x + 111f, p.y + 70f, 18f, Theme.STARDUST)
        kit.text(wdef.name, p.x + 124f, p.y + 74f, 12f, Theme.STARDUST, true)
        val descLines = wrap(kit, hero.desc, p.w - 32f, 13f)
        var ly = p.y + 122f
        for (line in descLines) {
            kit.text(line, p.x + 16f, ly, 13f, Theme.INK)
            ly += 18f
        }
        for (i in Data.DIFFICULTIES.indices) {
            val d = Data.DIFFICULTIES[i]
            val box = L.diffBtn(i)
            val sel = i == g.selectedDiff
            val pressed = gv.pressedControl == "select.diff.$i" && gv.uiId != -1
            val dy = if (pressed) 2f else 0f
            kit.panel(box.x, box.y + dy, box.w, box.h, 8f, if (sel) Theme.INK else (if (pressed) Theme.HULL_RAISED else Theme.BTN_DARK),
                if (sel) 0 else Theme.withAlpha(Theme.LINE, 220), 1f)
            kit.text(d.name, box.cx, box.y + 20f + dy, 13.5f, if (sel) Theme.VOID else Theme.INK, true, Theme.CENTER)
            kit.text("敌血×%.2f 伤害×%.2f".format(d.hp, d.damage), box.cx, box.y + 35f + dy, 8.5f,
                if (sel) Theme.withAlpha(Theme.VOID, 200) else Theme.INK_DIM, false, Theme.CENTER)
        }
        val d = Data.DIFFICULTIES[g.selectedDiff.coerceIn(0, Data.DIFFICULTIES.size - 1)]
        kit.text("敌人血量 ×%.2f　伤害 ×%.2f　星屑 ×%.2f".format(d.hp, d.damage, d.reward), p.x + 16f, 236f, 11f, Theme.INK_DIM)
        button(kit, L.sortieBtn, "出击", ST_GOLD, "select.sortie", fontSize = 18f, subLabel = "进入第 1 波")
    }

    // ---------- battle HUD ----------
    private fun drawHud(c: Canvas, kit: CanvasKit, L: Layout, now: Long, t: Double) {
        val g = gv.engine
        val p = g.p ?: return
        val run = g.run ?: return
        val vw = L.vw
        val overlay = L.overlayMode
        if (overlay) {
            // translucent backings so HUD stays readable over the field
            kit.panel(4f, 4f, 68f, 204f, 8f, Theme.withAlpha(Theme.VOID, 120))
            kit.panel(vw - 76f, 4f, 72f, 384f, 8f, Theme.withAlpha(Theme.VOID, 120))
            kit.panel(0f, 0f, vw / 2f, 390f, 0f, 0x00000000)
        }
        // left wing
        kit.fillCut(8f, 8f, 60f, 30f, 7f, Theme.SIGNAL)
        kit.text("Lv ${p.level}", 38f, 28f, 15f, Theme.ON_SIGNAL, true, Theme.CENTER, num = true)
        val barTop = 44f
        val barH = 120f
        val hpX = 21f
        val expX = 47f
        kit.rect(hpX, barTop, 20f, barH, Theme.BTN_DARK)
        val hpFrac = (p.hp / max(1.0, p.maxHp)).coerceIn(0.0, 1.0).toFloat()
        kit.rect(hpX, barTop + barH * (1f - hpFrac), 20f, barH * hpFrac, Theme.HIT)
        kit.rect(expX, barTop, 8f, barH, Theme.BTN_DARK)
        val xpFrac = (p.xp / max(1.0, p.nextXp.toDouble())).coerceIn(0.0, 1.0).toFloat()
        kit.rect(expX, barTop + barH * (1f - xpFrac), 8f, barH * xpFrac, Theme.SIGNAL)
        // life numbers
        val s1 = "${p.hp.coerceAtLeast(0.0).roundToInt()}"
        val s2 = "/${p.maxHp.roundToInt()}"
        val w1 = kit.textWidth(s1, 12f, num = true)
        val w2 = kit.textWidth(s2, 12f, num = true)
        val sx = 38f - (w1 + w2) / 2f
        kit.text(s1, sx, 179f, 12f, Theme.INK, true, Theme.LEFT, num = true)
        kit.text(s2, sx + w1, 179f, 12f, Theme.INK_DIM, true, Theme.LEFT, num = true)
        // shield pips
        val shields = p.shield.roundToInt().coerceAtLeast(0)
        if (shields > 0) {
            val shown = min(shields, 6)
            val totalW = shown * 10f
            var px = 38f - totalW / 2f + 5f
            val py = 190f
            for (i in 0 until shown) {
                val path = android.graphics.Path()
                path.moveTo(px, py - 5f); path.lineTo(px + 4f, py); path.lineTo(px, py + 5f); path.lineTo(px - 4f, py); path.close()
                kit.path(path, Theme.SIGNAL)
                px += 10f
            }
            if (shields > 6) kit.text("+${shields - 6}", 38f, 206f, 8.5f, Theme.SIGNAL, true, Theme.CENTER, num = true)
        }

        // right wing top: pause, wave, countdown, coins
        button(kit, L.pauseBtn, "", ST_DARK, "battle.pause", cut = 9f, iconKey = "pause", iconSize = 24f)
        val cx = vw - 38f
        val waveText = "第 ${run.wave} 波" + if (run.endless) " ∞" else ""
        kit.text(waveText, cx, 71f, 11f, Theme.INK_DIM, false, Theme.CENTER)
        val bossWave = g.isBossWave(run.wave)
        val countdown = ceil(run.waveTime).toInt().coerceAtLeast(0)
        val urgent = run.waveTime <= 5.0 && g.state == Screen.PLAYING
        var cdSize = 28f
        if (urgent && !g.lowFx) {
            val frac = run.waveTime - floor(run.waveTime)
            cdSize = 28f * (1f + 0.24f * frac.toFloat())
        }
        val cdColor = if (urgent || (bossWave && g.boss != null)) Theme.HIT else Theme.INK
        kit.text("$countdown", cx, 104f + (28f - cdSize) * 0.25f, cdSize, cdColor, true, Theme.CENTER, num = true)
        kit.text("${p.coins.coerceAtLeast(0.0).roundToLong()}", cx, 124f, 15f, Theme.STARDUST, true, Theme.CENTER, num = true)

        // weapon slots 2x3
        val order = g.weaponOrder()
        for (i in 0..5) {
            val box = L.weaponSlot(i)
            if (i < order.size) {
                drawSlot(kit, box, p.weapons[order[i]], 34f, null)
            } else {
                kit.dashedRect(box.x, box.y, box.w, box.h, Theme.withAlpha(Theme.LINE, 200), 1f, 4f, 3f)
            }
        }

        // skip level-up toggle
        val skipLv = run.skipLevelUp
        val lvBox = L.skipLvBtn
        val lvPressed = gv.pressedControl == "battle.skipLv" && gv.uiId != -1
        val lvDy = if (lvPressed) 2f else 0f
        kit.panel(lvBox.x, lvBox.y + lvDy, lvBox.w, lvBox.h, 7f, if (lvPressed) lighten(Theme.STARDUST, 20) else if (skipLv) Theme.STARDUST else Theme.BTN_DARK,
            if (skipLv) 0 else Theme.withAlpha(Theme.LINE, 230), 1.2f)
        val lvTextColor = if (skipLv) Theme.ON_STARDUST else Theme.INK
        val pending = p.pendingLevels
        val lvLine = "跳过升级" + if (pending > 0) "($pending)" else ""
        kit.text(lvLine, lvBox.cx, lvBox.y + 19f + lvDy, 10f, lvTextColor, true, Theme.CENTER)
        kit.text(if (skipLv) "已开启" else "关", lvBox.cx, lvBox.y + 34f + lvDy, if (skipLv) 10.5f else 10f, if (skipLv) Theme.ON_STARDUST else Theme.INK_DIM, skipLv, Theme.CENTER)

        // skip shop (long press)
        val ssBox = L.skipShopBtn
        val recorded = g.skipShopRecorded()
        val holding = gv.holdControl == "battle.skipShop" && gv.uiId != -1
        val ssPressed = holding
        val ssDy = if (ssPressed) 2f else 0f
        kit.panel(ssBox.x, ssBox.y + ssDy, ssBox.w, ssBox.h, 7f, Theme.BTN_DARK, if (recorded) Theme.STARDUST else Theme.withAlpha(Theme.LINE, 230), 1.2f)
        if (holding && gv.holdProgress > 0f) {
            kit.clipCut(ssBox.x, ssBox.y + ssDy, ssBox.w, ssBox.h, 7f)
            kit.rect(ssBox.x, ssBox.y + ssDy, ssBox.w * gv.holdProgress, ssBox.h, Theme.withAlpha(Theme.HIT, 150))
            c.restore()
        }
        val bossAlive = bossWave && !run.bossDead
        val ssLine = when {
            recorded -> "已记录"
            bossAlive -> "打完后跳过"
            else -> "跳过商店"
        }
        if (recorded) {
            kit.text(ssLine, ssBox.cx, ssBox.cy + 4f + ssDy, 12f, Theme.STARDUST, true, Theme.CENTER)
        } else {
            kit.text(ssLine, ssBox.cx, ssBox.y + 20f + ssDy, 10f, Theme.INK, true, Theme.CENTER)
            kit.text("长按", ssBox.cx, ssBox.y + 35f + ssDy, 9f, Theme.INK_DIM, false, Theme.CENTER)
        }

        // joystick
        val stickFixed = g.settings.stick == "fixed"
        if (stickFixed || gv.joyActive) {
            val bx = if (stickFixed) L.stickBaseX(g.settings) else gv.joyBaseX
            val by = if (stickFixed) L.stickBaseY(g.settings) else gv.joyBaseY
            val a = if (gv.joyActive) 1f else 0.45f
            kit.circle(bx, by, 52f, Theme.withAlpha(Theme.INK, (10 * a).toInt()))
            kit.circle(bx, by, 52f, Theme.withAlpha(Theme.INK, (70 * a).toInt()), true, 2f)
            kit.circle(bx + gv.joyKnobX, by + gv.joyKnobY, 22f, Theme.withAlpha(Theme.INK, (86 * a).toInt()))
            kit.circle(bx + gv.joyKnobX, by + gv.joyKnobY, 22f, Theme.withAlpha(Theme.INK, (130 * a).toInt()), true, 1.4f)
        }

        // low health / hurt vignette
        val low = p.hp > 0 && p.hp < p.maxHp * 0.35
        var a = if (low) (0.22 + 0.18 * sin(t * 5.0)).toFloat() else 0f
        val hurtAge = now - gv.hurtAt
        if (hurtAge in 0 until 280) a = max(a, (1f - hurtAge / 280f) * 0.55f)
        if (a > 0.02f) {
            if (g.lowFx) {
                kit.strokeRect(1.5f, 1.5f, vw - 3f, 387f, Theme.withAlpha(Theme.HIT, 220), 3f)
            } else {
                val edge = 26f
                val ea = (a * 150).toInt()
                kit.rect(0f, 0f, vw, edge, Theme.withAlpha(Theme.HIT, ea))
                kit.rect(0f, 390f - edge, vw, edge, Theme.withAlpha(Theme.HIT, ea))
                kit.rect(0f, 0f, edge, 390f, Theme.withAlpha(Theme.HIT, ea))
                kit.rect(vw - edge, 0f, edge, 390f, Theme.withAlpha(Theme.HIT, ea))
                kit.strokeRect(1.5f, 1.5f, vw - 3f, 387f, Theme.withAlpha(Theme.HIT, (a * 280).toInt().coerceAtMost(255)), 3f)
            }
        }
    }

    // ---------- level up ----------
    private fun iconForUpgrade(id: String): String = when (id) {
        "maxHp" -> "gem"
        "damagePct" -> "shot"
        "attackSpeed" -> "smg"
        "rangePct" -> "rail"
        "speedPct" -> "flame"
        "crit" -> "coil"
        "dodge" -> "flame"
        "lifeSteal" -> "axe"
        "pierce" -> "spear"
        "chain" -> "coil"
        "orbit" -> "blade"
        "extraProjectiles" -> "smg"
        "execute" -> "saw"
        "bossDamage" -> "rocket"
        "shield" -> "gem"
        else -> "gem"
    }

    private fun drawLevelUp(c: Canvas, kit: CanvasKit, L: Layout, now: Long, t: Double) {
        val g = gv.engine
        val p = g.p ?: return
        val vw = L.vw
        kit.rect(0f, 0f, vw, 390f, Theme.withAlpha(Theme.VOID, 196))
        // left stats panel (smaller, stays inside the left column and never moves the cards)
        val sp = L.statsPanel
        kit.panel(sp.x, sp.y, sp.w, sp.h, 10f, Theme.withAlpha(Theme.HULL, 235), Theme.withAlpha(Theme.LINE, 220), 1.2f)
        kit.text("当前属性", sp.x + 12f, sp.y + 24f, 13f, Theme.INK, true)
        val rows = g.statRows()
        val items = buildStatItems(rows)
        statColumn(kit, sp.x + 12f, sp.y + 30f, sp.w - 24f, items, 11.2f, 9.6f, sp.bottom - 6f)

        kit.text("升到 ${p.level} 级，选一项强化", 188f, 42f, 22f, Theme.INK, true)
        kit.text("还可选 ${p.pendingLevels} 次", 188f, 63f, 12f, Theme.INK_DIM)
        button(kit, L.levelSettingsBtn, "", ST_DARK, "levelup.settings", cut = 7f, iconKey = "gear", iconSize = 19f)

        val choices = g.upgradeChoices
        for (i in choices.indices) {
            val u = choices[i]
            val box = L.levelCard(i)
            val rc = Theme.RARITY[u.rarity.coerceIn(0, 3)]
            val id = "levelup.card.$i"
            val pressed = gv.pressedControl == id && gv.uiId != -1
            val dy = if (pressed) 2f else 0f
            kit.panel(box.x, box.y + dy, box.w, box.h, 10f, if (pressed) lighten(Theme.HULL, 16) else Theme.HULL, Theme.withAlpha(rc, 200), 1.5f)
            // rarity pips + name
            val pipStart = box.x + 14f
            val pipY = box.y + 20f + dy
            val pips = u.rarity + 1
            for (k in 0 until pips) {
                val cx0 = pipStart + k * 10f
                val path = android.graphics.Path()
                path.moveTo(cx0, pipY - 4.5f); path.lineTo(cx0 + 4f, pipY); path.lineTo(cx0, pipY + 4.5f); path.lineTo(cx0 - 4f, pipY); path.close()
                kit.path(path, rc)
            }
            kit.text(RARITY_NAMES.getOrElse(u.rarity) { "" }, pipStart + pips * 10f + 4f, pipY + 4f, 11f, rc, true)
            // icon
            val modKey = u.mods.keys.firstOrNull() ?: ""
            kit.circle(box.cx, box.y + 92f + dy, 42f, Theme.withAlpha(rc, 30))
            kit.icon(iconForUpgrade(modKey), box.cx, box.y + 92f + dy, 64f, rc, strokeWidth = 2f)
            // name
            kit.text(u.name, box.cx, box.y + 154f + dy, 19f, Theme.INK, true, Theme.CENTER)
            // description
            val descLines = wrap(kit, u.desc, box.w - 24f, 13f, true)
            var ly = box.y + 180f + dy
            for (line in descLines.take(2)) {
                kit.text(line, box.cx, ly, 13f, rc, true, Theme.CENTER)
                ly += 17f
            }
            // footer: current -> after
            val prev = g.previewValueText(u.mods)
            val prevLines = wrap(kit, prev, box.w - 20f, 11f)
            var fy = box.bottom - 14f + dy - (prevLines.size - 1) * 15f
            for (line in prevLines) {
                kit.text(line, box.cx, fy, 11f, Theme.INK_DIM, false, Theme.CENTER)
                fy += 15f
            }
        }
    }

    private fun drawGainBanner(kit: CanvasKit, L: Layout, gb: GainInfo, now: Long) {
        val age = now - gv.gainShownAt
        val total = GameView.GAIN_BANNER_MS
        var alpha = 255
        if (age < 140) alpha = (age / 140f * 255).toInt()
        else if (age > total - 260) alpha = ((total - age) / 260f * 255).toInt()
        alpha = alpha.coerceIn(0, 255)
        val w = 280f
        val h = 78f
        val x = L.vw / 2f - w / 2f
        val y = 112f
        val rc = Theme.RARITY[gb.rarity.coerceIn(0, 3)]
        val slide = if (alpha < 255 && age < 200) (1f - age / 140f) * 10f else 0f
        kit.panel(x, y - slide, w, h, 10f, Theme.withAlpha(Theme.HULL_RAISED, (alpha * 0.97f).toInt()), Theme.withAlpha(rc, alpha), 1.6f)
        kit.text("已获得", L.vw / 2f, y + 22f - slide, 11f, Theme.withAlpha(Theme.INK_DIM, alpha), false, Theme.CENTER)
        kit.text(gb.name, L.vw / 2f, y + 45f - slide, 18f, Theme.withAlpha(rc, alpha), true, Theme.CENTER)
        kit.text(gb.desc, L.vw / 2f, y + 64f - slide, 11.5f, Theme.withAlpha(Theme.INK, alpha), false, Theme.CENTER)
    }

    // ---------- shop ----------
    private fun drawShop(kit: CanvasKit, L: Layout, now: Long, t: Double) {
        val g = gv.engine
        val p = g.p ?: return
        val run = g.run ?: return
        val shop = g.shop ?: return
        val vw = L.vw
        kit.rect(0f, 0f, vw, 390f, Theme.VOID)
        kit.text("第 ${run.wave} 波后的补给站", 20f, 38f, 21f, Theme.INK, true)
        kit.text("${p.coins.coerceAtLeast(0.0).roundToLong()}", L.shopCoinsRight, 40f, 24f, Theme.STARDUST, true, Theme.RIGHT, num = true)
        button(kit, L.shopStatsBtn, "属性", ST_DARK, "shop.stats", fontSize = 12.5f, cut = 7f)
        button(kit, L.shopSettingsBtn, "", ST_DARK, "shop.settings", cut = 7f, iconKey = "gear", iconSize = 18f)

        for (i in 0..3) {
            val o = shop.offers.getOrNull(i) ?: continue
            val box = L.shopCard(i)
            val idBase = i
            var dx = 0f
            if (gv.shakeOffer == i && now - gv.shakeAt in 0 until 340) {
                val k = (now - gv.shakeAt) / 340f
                dx = (sin(k * PI * 6) * 7f * (1f - k)).toFloat()
            }
            val rc: Int
            val title: String
            val typeLine: String
            val descLine: String
            if (o.kind == "weapon") {
                val def = Data.weapon(o.refId)
                rc = Theme.RARITY[o.tier.coerceIn(0, 3)]
                title = def.name
                typeLine = "武器 · ${ROMAN[o.tier.coerceIn(0, 3)]}阶"
                descLine = weaponSummary(def, o.tier)
            } else {
                val it = Data.item(o.refId)
                rc = Theme.RARITY[it.rarity.coerceIn(0, 3)]
                title = it.name
                typeLine = "道具 · ${RARITY_NAMES.getOrElse(it.rarity) { "" }}"
                descLine = it.desc
            }
            val locked = o.locked && !o.sold
            kit.panel(box.x + dx, box.y, box.w, box.h, 10f, if (locked) Theme.HULL_RAISED else Theme.HULL, Theme.withAlpha(rc, 180), 1.4f)
            val contentAlpha = if (o.sold) 72 else 255
            // pips + rarity name
            val pips = o.tier.coerceIn(0, 3) + 1
            val pipY = box.y + 20f
            for (k in 0 until pips) {
                val cx0 = box.x + 14f + dx + k * 10f
                val path = android.graphics.Path()
                path.moveTo(cx0, pipY - 4.5f); path.lineTo(cx0 + 4f, pipY); path.lineTo(cx0, pipY + 4.5f); path.lineTo(cx0 - 4f, pipY); path.close()
                kit.path(path, Theme.withAlpha(rc, contentAlpha))
            }
            val rarName = if (o.kind == "weapon") "武器" else RARITY_NAMES.getOrElse(Data.item(o.refId).rarity) { "" }
            kit.text(rarName, box.x + 14f + dx + pips * 10f + 4f, pipY + 4f, 10.5f, Theme.withAlpha(rc, contentAlpha), true)
            // icon
            val iconKey = if (o.kind == "weapon") Data.weapon(o.refId).icon else "gem"
            kit.icon(iconKey, box.right - 12f - 17f + dx, box.y + 26f, 34f, Theme.withAlpha(rc, contentAlpha))
            // name / type / desc
            val titleSize = if (title.length >= 6) 15.5f else 17f
            kit.text(title, box.x + 12f + dx, box.y + 64f, titleSize, Theme.withAlpha(Theme.INK, contentAlpha), true)
            kit.text(typeLine, box.x + 12f + dx, box.y + 81f, 11f, Theme.withAlpha(Theme.INK_DIM, contentAlpha))
            val dlines = wrap(kit, descLine, box.w - 24f, 11.5f)
            var ly = box.y + 99f
            for (line in dlines.take(3)) {
                kit.text(line, box.x + 12f + dx, ly, 11.5f, Theme.withAlpha(Theme.INK, contentAlpha))
                ly += 14.5f
            }
            // bottom actions
            val by = box.bottom - 10f - 44f
            if (o.sold) {
                kit.text("卖完了～", box.cx + dx, by + 30f, 14f, Theme.OK, true, Theme.CENTER)
            } else {
                val buyBox = Box(box.x + 10f + dx, by, box.w - 20f - 6f - 44f, 44f)
                val lockBox = Box(box.right - 10f - 44f + dx, by, 44f, 44f)
                val afford = p.coins >= o.cost
                val bid = "shop.buy.$i"
                val pressedBuy = gv.pressedControl == bid && gv.uiId != -1
                val bdy = if (pressedBuy) 2f else 0f
                kit.panel(buyBox.x, buyBox.y + bdy, buyBox.w, buyBox.h, 8f,
                    if (afford) (if (pressedBuy) lighten(Theme.STARDUST, 22) else Theme.STARDUST) else (if (pressedBuy) Theme.HULL_RAISED else Theme.HULL),
                    if (afford) 0 else Theme.withAlpha(Theme.LINE, 180), 1f)
                val lw = kit.textWidth("购买", 13.5f, true)
                val cw = kit.textWidth("${o.cost}", 13.5f, num = true)
                val st = buyBox.cx - (lw + 5f + cw) / 2f
                kit.text("购买", st, buyBox.y + 27f + bdy, 13.5f, if (afford) Theme.ON_STARDUST else Theme.INK_DIM, true)
                kit.text("${o.cost}", st + lw + 5f, buyBox.y + 27f + bdy, 13.5f, if (afford) Theme.ON_STARDUST else Theme.INK_DIM, true, num = true)
                val lid = "shop.lock.$i"
                button(kit, lockBox, "", if (o.locked) ST_OK else ST_DARK, lid, cut = 8f, iconKey = "lock", iconSize = 20f)
            }
        }
        // weapon bar
        kit.text("武器 ${p.weapons.size}/6　点一下可合成或回收", 20f, 310f, 12f, Theme.INK_DIM)
        val order = g.weaponOrder()
        for (i in 0..5) {
            val box = L.shopSlot(i)
            if (i < order.size) {
                val idx = order[i]
                drawSlot(kit, box, p.weapons[idx], 48f, "shop.slot.$i", mergeGlow = g.canMergeAt(idx))
            } else {
                kit.dashedRect(box.x, box.y, box.w, box.h, Theme.withAlpha(Theme.LINE, 200), 1f, 4f, 3f)
            }
        }
        // reroll
        val cost = g.rerollCost()
        val rb = L.rerollBtn
        val rPressed = gv.pressedControl == "shop.reroll" && gv.uiId != -1
        val rdx = if (gv.shakeRerollAt > 0 && now - gv.shakeRerollAt in 0 until 320) {
            (sin((now - gv.shakeRerollAt) / 320f * PI * 6) * 5f * (1 - (now - gv.shakeRerollAt) / 320f)).toFloat()
        } else 0f
        button(kit, Box(rb.x + rdx, rb.y, rb.w, rb.h), "", ST_DARK, "shop.reroll", cut = 9f)
        val lw2 = kit.textWidth("刷新", 14f, true)
        val cw2 = kit.textWidth("$cost", 14f, num = true)
        val st2 = rb.cx + rdx - (lw2 + 5f + cw2) / 2f
        val dy2 = if (rPressed) 2f else 0f
        kit.text("刷新", st2, rb.y + 29f + dy2, 14f, Theme.INK, true)
        kit.text("$cost", st2 + lw2 + 5f, rb.y + 29f + dy2, 14f, Theme.STARDUST, true, num = true)
        button(kit, L.nextBtn, "开始第 ${run.wave + 1} 波", ST_GOLD, "shop.next", fontSize = 16.5f)
    }

    // ---------- pause ----------
    private fun drawPause(kit: CanvasKit, L: Layout, now: Long, t: Double) {
        val g = gv.engine
        val p = g.p ?: return
        val run = g.run ?: return
        val vw = L.vw
        kit.text("已暂停", 64f, 100f, 32f, Theme.INK, true)
        kit.text("第 ${run.wave} 波，剩余 ${ceil(run.waveTime).toInt().coerceAtLeast(0)} 秒", 64f, 126f, 13f, Theme.INK_DIM)
        button(kit, L.continueBtn, "继续战斗", ST_GOLD, "pause.resume", fontSize = 15.5f)
        button(kit, L.pauseSettingsBtn, "设置", ST_DARK, "pause.settings", fontSize = 15.5f)
        button(kit, L.pauseQuitBtn, "退出本局", ST_DANGER, "pause.quit", fontSize = 15.5f)

        val box = L.pausePanel
        kit.panel(box.x, box.y, box.w, box.h, 10f, Theme.HULL, Theme.withAlpha(Theme.LINE, 200), 1.2f)
        kit.text("当前构筑", box.x + 18f, box.y + 32f, 14f, Theme.INK, true)
        val rows = g.statRows()
        val items = buildStatItems(rows)
        // split by group into 3 columns
        val colW = (box.w - 36f - 16f) / 3f
        val cols = Array(3) { ArrayList<StatItem>() }
        var ci = -1
        for (it in items) {
            if (it.header != null) ci++
            if (ci in 0..2) cols[ci].add(it)
        }
        for (i in 0 until 3) {
            statColumn(kit, box.x + 18f + i * (colW + 8f), box.y + 40f, colW, cols[i], 14.4f, 9.3f, box.y + 232f)
        }
        // weapons row
        val order = g.weaponOrder()
        val wy = box.y + 238f
        for (i in 0 until min(6, order.size)) {
            val w = p.weapons[order[i]]
            val def = Data.weapon(w.id)
            val rc = Theme.RARITY[w.tier.coerceIn(0, 3)]
            val bx = box.x + 18f + i * 43f
            kit.fillCut(bx, wy, 40f, 40f, 6f, Theme.HULL_RAISED)
            kit.rect(bx, wy + 38f, 40f, 2f, rc)
            kit.icon(def.icon, bx + 20f, wy + 19f, 25f, Theme.INK)
            kit.text(ROMAN[w.tier.coerceIn(0, 3)], bx + 37f, wy + 37f, 9f, rc, true, Theme.RIGHT)
        }
        val itemCount = p.items.values.sum()
        kit.text("持有道具 $itemCount 件", box.x + 18f, box.bottom - 14f, 11.5f, Theme.INK_DIM)
    }

    // ---------- result ----------
    private fun drawResult(kit: CanvasKit, L: Layout, now: Long, t: Double) {
        val g = gv.engine
        val p = g.p ?: return
        val run = g.run ?: return
        val vw = L.vw
        val win = g.resultWin
        kit.rect(0f, 0f, vw, 390f, Theme.VOID)
        drawStars(kit, t)
        kit.text(if (win) "星域航线已恢复！" else "本次信号中断", 40f, 56f, 27f, if (win) Theme.STARDUST else Theme.HIT, true)
        val desc = if (win) "你已完成标准模式。可以重开一局，或带着当前构筑进入无尽星域。" else "没有永久成长损失，下一局会从完全公平的状态重新开始。"
        val lines = wrap(kit, desc, 300f, 13f)
        var ly = 80f
        for (line in lines.take(3)) {
            kit.text(line, 40f, ly, 13f, Theme.INK_DIM)
            ly += 18f
        }
        val hero = Data.hero(p.heroId)
        val tint = com.starfall.survivor.core.rgb(hero.tintHex)
        kit.circle(90f, 174f, 48f, Theme.withAlpha(tint, 20))
        gv.sprites.draw(kit.c, "player", 90f, 174f, 100f, 0f, 255, false, tint)
        if (g.resultNewBest) {
            kit.text("刷新最佳记录", 156f, 160f, 13.5f, Theme.OK, true)
        } else {
            kit.text("未刷新最佳记录", 156f, 160f, 12.5f, Theme.INK_DIM)
        }
        val order = g.weaponOrder()
        for (i in 0 until min(6, order.size)) {
            val w = p.weapons[order[i]]
            val def = Data.weapon(w.id)
            val rc = Theme.RARITY[w.tier.coerceIn(0, 3)]
            val bx = 156f + i * 36f
            val by = 178f
            kit.fillCut(bx, by, 32f, 32f, 6f, Theme.HULL)
            kit.rect(bx, by + 30f, 32f, 2f, rc)
            kit.icon(def.icon, bx + 16f, by + 15f, 20f, Theme.INK)
            kit.text(ROMAN[w.tier.coerceIn(0, 3)], bx + 29f, by + 30f, 8f, rc, true, Theme.RIGHT)
        }
        val itemCount = p.items.values.sum()
        val stats = listOf(
            "抵达波次" to "${run.wave}",
            "总击杀" to "${run.kills}",
            "存活时间" to fmtTime(run.time),
            "造成伤害" to "${run.damage.roundToLong()}",
            "承受伤害" to "${run.taken.roundToLong()}",
            "角色等级" to "${p.level}",
            "持有道具总数" to "$itemCount",
            "剩余星屑" to "${p.coins.coerceAtLeast(0.0).roundToLong()}"
        )
        for (i in stats.indices) {
            val box = L.resultCell(i)
            kit.panel(box.x, box.y, box.w, box.h, 8f, Theme.HULL, Theme.withAlpha(Theme.LINE, 180), 1f)
            kit.text(stats[i].first, box.x + 14f, box.y + 21f, 11f, Theme.INK_DIM)
            kit.text(stats[i].second, box.x + 14f, box.y + 50f, 24f, Theme.INK, true, num = true)
        }
        if (g.resultEndlessAvailable) {
            button(kit, L.menuBtnWin, "回主菜单", ST_DARK, "result.menu", fontSize = 14f)
            button(kit, L.retryBtnWin, "重开", ST_DARK, "result.retry", fontSize = 14f)
            button(kit, L.endlessBtn, "继续无尽", ST_GOLD, "result.endless", fontSize = 15.5f)
        } else {
            button(kit, L.menuBtnLose, "回主菜单", ST_DARK, "result.menu", fontSize = 14f)
            button(kit, L.retryBtnLose, "重开", ST_GOLD, "result.retry", fontSize = 16f)
        }
    }

    // ---------- overlays ----------
    private fun drawOverlay(kit: CanvasKit, L: Layout, ov: Overlay, now: Long, t: Double) {
        val vw = L.vw
        when (ov) {
            is Overlay.Settings -> {
                kit.rect(0f, 0f, vw, 390f, Theme.withAlpha(Theme.VOID, 196))
                drawSettings(kit, L)
            }
            is Overlay.Stats -> {
                kit.rect(0f, 0f, vw, 390f, Theme.withAlpha(Theme.VOID, 196))
                drawStatsSheet(kit, L)
            }
            is Overlay.WeaponSheet -> {
                kit.rect(0f, 0f, vw, 390f, Theme.withAlpha(Theme.VOID, 196))
                drawWeaponSheet(kit, L, ov.weapon)
            }
            is Overlay.Confirm -> {
                kit.rect(0f, 0f, vw, 390f, Theme.withAlpha(Theme.VOID, 150))
                drawConfirm(kit, L, ov)
            }
            is Overlay.StickSetup -> {
                kit.rect(0f, 0f, vw, 390f, Theme.withAlpha(Theme.VOID, 150))
                drawStickSetup(kit, L)
            }
        }
    }

    private fun drawSlider(kit: CanvasKit, track: Box, value: Double, muted: Boolean, label: String, id: String) {
        val v = value.coerceIn(0.0, 1.0).toFloat()
        val x0 = track.x + 8f
        val x1 = track.right - 8f
        val cy = track.cy
        kit.roundedRect(x0, cy - 3f, x1 - x0, 6f, 3f, Theme.BTN_DARK)
        val kx = x0 + (x1 - x0) * v
        kit.roundedRect(x0, cy - 3f, max(0f, kx - x0), 6f, 3f, if (muted) Theme.INK_DIM else Theme.STARDUST)
        kit.circle(kx, cy, 8f, Theme.withAlpha(Theme.STARDUST, if (muted) 90 else 255))
        kit.circle(kx, cy, 8f, Theme.INK, true, 1.2f)
    }

    private fun drawSettings(kit: CanvasKit, L: Layout) {
        val g = gv.engine
        val s = g.settings
        val sh = L.settingsSheet
        kit.panel(sh.x, sh.y, sh.w, sh.h, 10f, Theme.HULL, Theme.withAlpha(Theme.LINE, 230), 1.4f)
        kit.text("设置", sh.x + 22f, sh.y + 36f, 22f, Theme.INK, true)
        button(kit, L.settingsDoneBtn, "完成", ST_GOLD, "settings.done", fontSize = 13f, cut = 7f)
        val y0 = L.setRowY0
        // left column
        kit.text("音效", L.setLX, y0 + 28f, 13f, Theme.INK)
        drawSlider(kit, L.sfxTrack(), s.volume, s.mute, "音效", "settings.sfxSlider")
        toggle(kit, L.sfxMuteBtn(), !s.mute, if (s.mute) "静音" else "有声", "settings.muteSfx")
        kit.text("音乐", L.setLX, y0 + 76f, 13f, Theme.INK)
        drawSlider(kit, L.musicTrack(), s.music, s.musicMute, "音乐", "settings.musicSlider")
        toggle(kit, L.musicMuteBtn(), !s.musicMute, if (s.musicMute) "静音" else "有声", "settings.muteMusic")
        kit.text("特效", L.setLX, y0 + 124f, 13f, Theme.INK)
        val fxNames = listOf("高", "中", "低")
        val fxs = listOf("high", "mid", "low")
        for (i in 0 until 3) {
            val selected = s.fx == fxs[i]
            val box = L.fxBtn(i)
            val pressed = gv.pressedControl == "settings.fx.$i" && gv.uiId != -1
            val dy = if (pressed) 2f else 0f
            kit.panel(box.x, box.y + dy, box.w, box.h, 7f, if (selected) Theme.INK else (if (pressed) Theme.HULL_RAISED else Theme.BTN_DARK), if (selected) 0 else Theme.withAlpha(Theme.LINE, 220), 1.1f)
            kit.text(fxNames[i], box.cx, box.y + 23f + dy, 13f, if (selected) Theme.VOID else Theme.INK, selected, Theme.CENTER)
        }
        kit.text("命中震屏", L.setLX, y0 + 172f, 13f, Theme.INK)
        toggle(kit, L.shakeBtn(), s.shake, if (s.shake) "开" else "关", "settings.shake")
        kit.text("设备震动", L.setLX, y0 + 220f, 13f, Theme.INK)
        toggle(kit, L.vibBtn(), s.vibration, if (s.vibration) "开" else "关", "settings.vib")
        // right column
        kit.text("摇杆", L.setRX, y0 + 28f, 13f, Theme.INK)
        val floatSel = s.stick != "fixed"
        val fb = L.stickFloatBtn()
        val ffPressed = gv.pressedControl == "settings.stick.float" && gv.uiId != -1
        val fdy = if (ffPressed) 2f else 0f
        kit.panel(fb.x, fb.y + fdy, fb.w, fb.h, 7f, if (floatSel) Theme.INK else Theme.BTN_DARK, if (floatSel) 0 else Theme.withAlpha(Theme.LINE, 220), 1.1f)
        kit.text("跟随手指", fb.cx, fb.y + 23f + fdy, 11.5f, if (floatSel) Theme.VOID else Theme.INK, floatSel, Theme.CENTER)
        val xb = L.stickFixedBtn()
        val fxPressed = gv.pressedControl == "settings.stick.fixed" && gv.uiId != -1
        val xdy = if (fxPressed) 2f else 0f
        kit.panel(xb.x, xb.y + xdy, xb.w, xb.h, 7f, if (!floatSel) Theme.INK else Theme.BTN_DARK, if (!floatSel) 0 else Theme.withAlpha(Theme.LINE, 220), 1.1f)
        kit.text("固定位置", xb.cx, xb.y + 23f + xdy, 11.5f, if (!floatSel) Theme.VOID else Theme.INK, !floatSel, Theme.CENTER)
        button(kit, L.placeStickBtn(), "重新放置摇杆", if (floatSel) ST_GREY else ST_DARK, "settings.placeStick", fontSize = 12.5f, cut = 7f)
        val hasRun = g.run != null && g.state != Screen.MENU
        val qb = L.quitRunBtn()
        button(kit, qb, "退出本局", if (hasRun) ST_DANGER else ST_GREY, "settings.quitRun", fontSize = 14f)
    }

    private fun drawStatsSheet(kit: CanvasKit, L: Layout) {
        val g = gv.engine
        val p = g.p ?: return
        val sh = L.statsSheet
        kit.panel(sh.x, sh.y, sh.w, sh.h, 10f, Theme.HULL, Theme.withAlpha(Theme.LINE, 230), 1.4f)
        kit.text("当前属性", sh.x + 20f, sh.y + 38f, 21f, Theme.INK, true)
        val cw = (sh.w - 40f - 16f) / 2f
        val items = buildStatItems(g.statRows())
        val half = (items.size + 1) / 2
        statColumn(kit, sh.x + 20f, sh.y + 54f, cw, items.subList(0, half), 15.2f, 11.6f, sh.bottom - 10f)
        statColumn(kit, sh.x + 20f + cw + 16f, sh.y + 54f, cw, items.subList(half, items.size), 15.2f, 11.6f, sh.bottom - 10f)
        button(kit, L.statsCloseBtn, "关闭", ST_DARK, "stats.close", fontSize = 12.5f, cut = 7f)
    }

    private fun indexOfWeapon(w: Weapon): Int {
        val p = gv.engine.p ?: return -1
        for (i in p.weapons.indices) if (p.weapons[i] === w) return i
        return -1
    }

    private fun drawWeaponSheet(kit: CanvasKit, L: Layout, w: Weapon) {
        val g = gv.engine
        val idx = indexOfWeapon(w)
        val sh = L.weaponSheet
        kit.panel(sh.x, sh.y, sh.w, sh.h, 10f, Theme.HULL, Theme.withAlpha(Theme.LINE, 230), 1.4f)
        if (idx < 0) return
        val def = Data.weapon(w.id)
        val rc = Theme.RARITY[w.tier.coerceIn(0, 3)]
        // slot preview
        val sx = sh.x + 18f
        val sy = sh.y + 18f
        kit.fillCut(sx, sy, 56f, 56f, 7f, Theme.HULL_RAISED)
        kit.rect(sx, sy + 54f, 56f, 2f, rc)
        kit.icon(def.icon, sx + 28f, sy + 27f, 36f, Theme.INK)
        kit.text(ROMAN[w.tier.coerceIn(0, 3)], sx + 54f, sy + 54f, 11f, rc, true, Theme.RIGHT)
        kit.text("${def.name} ${ROMAN[w.tier.coerceIn(0, 3)]}", sx + 68f, sy + 24f, 20f, Theme.INK, true)
        val st = g.weaponStats(w)
        kit.text("伤害 ${st.damage.roundToInt()}　冷却 %.2f 秒　射程 ${st.range.roundToInt()}".format(st.cooldown), sx + 68f, sy + 45f, 12f, Theme.INK_DIM)
        val canMerge = g.canMergeAt(idx)
        val desc = when {
            canMerge -> "另有一把同名同阶，可合成为 ${ROMAN[(w.tier + 1).coerceAtMost(3)]} 阶。"
            w.tier >= 3 -> "已达最高阶，无法继续合成。"
            else -> "没有同名同阶武器，无法合成。"
        }
        var ly = sh.y + 108f
        for (line in wrap(kit, desc, sh.w - 36f, 12.5f).take(2)) {
            kit.text(line, sx, ly, 12.5f, Theme.INK_DIM)
            ly += 17f
        }
        val mergeLabel = if (w.tier >= 3) "已是最高阶" else "合成为 ${ROMAN[(w.tier + 1).coerceAtMost(3)]} 阶"
        button(kit, L.weaponMergeBtn, mergeLabel, if (canMerge) ST_GOLD else ST_GREY, "weapon.merge", fontSize = 13.5f, cut = 8f)
        val value = g.recycleValue(w)
        button(kit, L.weaponRecycleBtn, "转转回收 +$value", ST_DARK, "weapon.recycle", fontSize = 13.5f, cut = 8f)
        button(kit, L.weaponCloseBtn, "关闭", ST_DARK, "weapon.close", fontSize = 12.5f, cut = 7f)
    }

    private fun drawConfirm(kit: CanvasKit, L: Layout, ov: Overlay.Confirm) {
        val sh = L.confirmSheet
        kit.panel(sh.x, sh.y, sh.w, sh.h, 10f, Theme.HULL, Theme.withAlpha(Theme.LINE, 230), 1.4f)
        kit.text(ov.title, sh.x + 22f, sh.y + 40f, 20f, Theme.INK, true)
        val lines = wrap(kit, ov.message, sh.w - 44f, 12f)
        var ly = sh.y + 66f
        for (line in lines.take(3)) {
            kit.text(line, sh.x + 22f, ly, 12f, Theme.INK_DIM)
            ly += 16f
        }
        button(kit, L.confirmCancelBtn, "取消", ST_DARK, "confirm.cancel", fontSize = 12.5f, cut = 7f)
        button(kit, L.confirmOkBtn, ov.okLabel, ST_DANGER, "confirm.ok", fontSize = 12.5f, cut = 7f)
    }

    private fun drawStickSetup(kit: CanvasKit, L: Layout) {
        val vw = L.vw
        // top hint
        val hint = "把摇杆拖到顺手的位置"
        val hw = kit.textWidth(hint, 13f, true) + 36f
        kit.panel(vw / 2f - hw / 2f, 16f, hw, 36f, 8f, Theme.HULL_RAISED, Theme.withAlpha(Theme.LINE, 230), 1.2f)
        kit.text(hint, vw / 2f, 39f, 13f, Theme.INK, true, Theme.CENTER)
        // stick position preview
        val sx = gv.stickSetupX
        val sy = gv.stickSetupY
        kit.circle(sx, sy, 55f, Theme.withAlpha(Theme.STARDUST, 36))
        kit.circle(sx, sy, 55f, Theme.withAlpha(Theme.STARDUST, 230), true, 2.5f)
        kit.circle(sx, sy, 55f, Theme.withAlpha(Theme.STARDUST, 140), true, 1.5f)
        kit.text("拖动", sx, sy + 4.5f, 12f, Theme.INK, true, Theme.CENTER)
        kit.circle(sx, sy, 22f, Theme.withAlpha(Theme.INK, 90))
        kit.circle(sx, sy, 22f, Theme.withAlpha(Theme.INK, 150), true, 1.5f)
        button(kit, L.stickCancelBtn, "取消", ST_DARK, "stickset.cancel", fontSize = 13.5f)
        button(kit, L.stickDefaultBtn, "恢复默认", ST_DARK, "stickset.default", fontSize = 13.5f)
        button(kit, L.stickSaveBtn, "保存位置", ST_GOLD, "stickset.save", fontSize = 13.5f)
    }

    // ---------- toasts ----------
    private fun drawToasts(kit: CanvasKit, L: Layout, now: Long) {
        val list = gv.toasts
        var idx = 0
        for (i in list.indices.reversed()) {
            val tm = list[i]
            val age = now - tm.at
            if (age > 1700L) continue
            if (idx >= 4) break
            val alpha = if (age > 1400L) ((1700L - age) / 300f * 255f).toInt().coerceIn(0, 255) else 255
            val tw = kit.textWidth(tm.text, 12.5f, true)
            val w = tw + 30f
            val x = L.vw / 2f - w / 2f
            val y = 390f - 76f - 28f - idx * 28f
            kit.panel(x, y, w, 24f, 6f, Theme.withAlpha(if (tm.bad) Theme.DANGER_FILL else Theme.HULL_RAISED, alpha),
                Theme.withAlpha(if (tm.bad) Theme.HIT else Theme.LINE, (alpha * 0.8f).toInt()), 1f)
            kit.text(tm.text, L.vw / 2f, y + 16.5f, 12.5f, Theme.withAlpha(if (tm.bad) Theme.ON_DANGER else Theme.INK, alpha), true, Theme.CENTER)
            idx++
        }
    }
}
