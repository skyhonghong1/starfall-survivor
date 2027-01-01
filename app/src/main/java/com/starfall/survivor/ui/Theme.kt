package com.starfall.survivor.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.PathParser
import com.starfall.survivor.core.ICON_PATHS

object Theme {
    const val VOID = 0xFF15132C.toInt()
    const val FIELD = 0xFF1B1938.toInt()
    const val HULL = 0xFF25224A.toInt()
    const val HULL_RAISED = 0xFF312D5E.toInt()
    const val LINE = 0xFF4D4885.toInt()
    const val INK = 0xFFF3F0FF.toInt()
    const val INK_DIM = 0xFFACA8D4.toInt()
    const val STARDUST = 0xFFFFC857.toInt()
    const val ON_STARDUST = 0xFF231A00.toInt()
    const val SIGNAL = 0xFF63E6E2.toInt()
    const val ON_SIGNAL = 0xFF062523.toInt()
    const val HIT = 0xFFFF5D6C.toInt()
    const val OK = 0xFF7EE0A0.toInt()
    const val DANGER_FILL = 0xFF5C2540.toInt()
    const val ON_DANGER = 0xFFFFD5DA.toInt()
    const val BTN_DARK = 0xFF0D0C1E.toInt()
    const val ON_OK_DARK = 0xFF06210F.toInt()

    val RARITY = intArrayOf(0xFFB9BED6.toInt(), 0xFF5AA9FF.toInt(), 0xFFC08BFF.toInt(), 0xFFFF8A3D.toInt())

    @Volatile private var fontsLoaded = false
    @Volatile var titleTypeface: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
        private set
    @Volatile var bodyTypeface: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        private set
    @Volatile var numTypeface: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        private set

    /** Loads the bundled subset of Noto Sans CJK SC (see assets/fonts/OFL.txt); falls back to system fonts. */
    fun loadFonts(ctx: Context) {
        if (fontsLoaded) return
        try {
            val reg = Typeface.createFromAsset(ctx.assets, "fonts/NotoSansSC-Regular.otf")
            val bold = Typeface.createFromAsset(ctx.assets, "fonts/NotoSansSC-Bold.otf")
            bodyTypeface = reg
            titleTypeface = bold
            numTypeface = bold
            fontsLoaded = true
        } catch (_: Throwable) {
            // keep system typefaces
        }
    }

    fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    const val LEFT = 0
    const val CENTER = 1
    const val RIGHT = 2
}

class CanvasKit(val c: Canvas) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()
    private val rectF = RectF()

    fun cutPath(x: Float, y: Float, w: Float, h: Float, cut: Float): Path {
        val p = Path()
        val c = cut.coerceAtMost(minOf(w, h) / 2f)
        p.moveTo(x + c, y)
        p.lineTo(x + w, y)
        p.lineTo(x + w, y + h - c)
        p.lineTo(x + w - c, y + h)
        p.lineTo(x, y + h)
        p.lineTo(x, y + c)
        p.close()
        return p
    }

    fun fillCut(x: Float, y: Float, w: Float, h: Float, cut: Float, color: Int) {
        fill.color = color
        c.drawPath(cutPath(x, y, w, h, cut), fill)
    }

    fun panel(x: Float, y: Float, w: Float, h: Float, cut: Float, fillColor: Int, borderColor: Int = 0, borderW: Float = 1f) {
        val p = cutPath(x, y, w, h, cut)
        fill.color = fillColor
        c.drawPath(p, fill)
        if (borderColor != 0) {
            stroke.color = borderColor
            stroke.strokeWidth = borderW
            stroke.pathEffect = null
            c.drawPath(p, stroke)
        }
    }

    fun clipCut(x: Float, y: Float, w: Float, h: Float, cut: Float) {
        c.save()
        c.clipPath(cutPath(x, y, w, h, cut))
    }

    fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) {
        fill.color = color
        c.drawRect(x, y, x + w, y + h, fill)
    }

    fun strokeRect(x: Float, y: Float, w: Float, h: Float, color: Int, width: Float = 1f) {
        stroke.color = color
        stroke.strokeWidth = width
        stroke.pathEffect = null
        c.drawRect(x, y, x + w, y + h, stroke)
    }

    fun dashedRect(x: Float, y: Float, w: Float, h: Float, color: Int, width: Float = 1f, on: Float = 4f, off: Float = 3f) {
        stroke.color = color
        stroke.strokeWidth = width
        stroke.pathEffect = DashPathEffect(floatArrayOf(on, off), 0f)
        c.drawRect(x, y, x + w, y + h, stroke)
        stroke.pathEffect = null
    }

    fun roundedRect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) {
        fill.color = color
        rectF.set(x, y, x + w, y + h)
        c.drawRoundRect(rectF, r, r, fill)
    }

    fun circle(cx: Float, cy: Float, r: Float, color: Int, strokeOnly: Boolean = false, width: Float = 1f) {
        if (strokeOnly) {
            stroke.color = color; stroke.strokeWidth = width; stroke.pathEffect = null
            c.drawCircle(cx, cy, r, stroke)
        } else {
            fill.color = color
            c.drawCircle(cx, cy, r, fill)
        }
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float = 1f, dashed: Boolean = false) {
        stroke.color = color
        stroke.strokeWidth = width
        stroke.pathEffect = if (dashed) DashPathEffect(floatArrayOf(6f, 5f), 0f) else null
        c.drawLine(x1, y1, x2, y2, stroke)
        stroke.pathEffect = null
    }

    fun path(p: Path, color: Int, fillPath: Boolean = true, strokeWidth: Float = 1f) {
        if (fillPath) {
            fill.color = color
            c.drawPath(p, fill)
        } else {
            stroke.color = color
            stroke.strokeWidth = strokeWidth
            stroke.pathEffect = null
            c.drawPath(p, stroke)
        }
    }

    fun text(
        s: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false,
        align: Int = Theme.LEFT, alpha: Int = 255, num: Boolean = false
    ) {
        textP.textSize = size
        textP.color = color
        textP.alpha = alpha
        textP.typeface = when {
            num -> Theme.numTypeface
            bold -> Theme.titleTypeface
            else -> Theme.bodyTypeface
        }
        textP.textAlign = when (align) {
            Theme.CENTER -> Paint.Align.CENTER
            Theme.RIGHT -> Paint.Align.RIGHT
            else -> Paint.Align.LEFT
        }
        c.drawText(s, x, y, textP)
    }

    fun textWidth(s: String, size: Float, bold: Boolean = false, num: Boolean = false): Float {
        textP.textSize = size
        textP.typeface = when {
            num -> Theme.numTypeface
            bold -> Theme.titleTypeface
            else -> Theme.bodyTypeface
        }
        return textP.measureText(s)
    }

    /** Draws an SVG icon from the prototype (viewBox 32x32, stroke style). */
    fun icon(key: String, cx: Float, cy: Float, size: Float, color: Int, strokeWidth: Float = 2f, alpha: Int = 255) {
        val src = IconBank.path(key) ?: return
        c.save()
        val sc = size / 32f
        c.translate(cx - 16f * sc, cy - 16f * sc)
        c.scale(sc, sc)
        stroke.color = color
        stroke.alpha = alpha
        stroke.strokeWidth = strokeWidth
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeJoin = Paint.Join.ROUND
        stroke.pathEffect = null
        c.drawPath(src, stroke)
        c.restore()
    }
}

object IconBank {
    private val cache = HashMap<String, Path?>()
    fun path(key: String): Path? {
        if (cache.containsKey(key)) return cache[key]
        val d = ICON_PATHS[key]
        val p = if (d == null) null else try {
            PathParser.createPathFromPathData(d)
        } catch (_: Throwable) { null }
        cache[key] = p
        return p
    }
}

data class Box(val x: Float, val y: Float, val w: Float, val h: Float) {
    fun contains(px: Float, py: Float): Boolean = px >= x && px <= x + w && py >= y && py <= y + h
    val right: Float get() = x + w
    val bottom: Float get() = y + h
    val cx: Float get() = x + w / 2f
    val cy: Float get() = y + h / 2f
    fun shrink(d: Float) = Box(x + d, y + d, w - 2 * d, h - 2 * d)
}
