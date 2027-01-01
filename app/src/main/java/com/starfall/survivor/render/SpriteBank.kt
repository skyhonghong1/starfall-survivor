package com.starfall.survivor.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF

class SpriteBank {
    private val sources = HashMap<String, Bitmap>()
    private val tintedCache = HashMap<String, Bitmap>()
    private val flashCache = HashMap<String, Bitmap>()
    private val darkCache = HashMap<String, Bitmap>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val dst = RectF()

    fun load(context: Context) {
        for (id in IDS) {
            try {
                context.assets.open("sprites/$id.webp").use { input ->
                    BitmapFactory.decodeStream(input)?.let { sources[id] = it }
                }
            } catch (_: Throwable) { }
        }
    }

    val loaded: Boolean get() = IDS.all { sources.containsKey(it) }

    private fun makeBitmap(w: Int, h: Int): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

    private fun silhouette(id: String): Bitmap? {
        flashCache[id]?.let { return it }
        val src = sources[id] ?: return null
        val bmp = makeBitmap(src.width, src.height)
        val c = Canvas(bmp)
        c.drawBitmap(src, 0f, 0f, null)
        val p = Paint()
        p.color = 0xFFF5F5F3.toInt()
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
        flashCache[id] = bmp
        return bmp
    }

    private fun dark(id: String): Bitmap? {
        darkCache[id]?.let { return it }
        val src = silhouette(id) ?: return null
        val bmp = makeBitmap(src.width, src.height)
        val c = Canvas(bmp)
        c.drawBitmap(src, 0f, 0f, null)
        val p = Paint()
        p.color = 0xD90A0B0D.toInt()
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
        darkCache[id] = bmp
        return bmp
    }

    fun tinted(id: String, color: Int): Bitmap? {
        val key = "$id|$color"
        tintedCache[key]?.let { return it }
        val src = sources[id] ?: return null
        val pad = maxOf(2, Math.round(src.width * 0.015f))
        val w = src.width + pad * 2
        val h = src.height + pad * 2
        val bmp = makeBitmap(w, h)
        val c = Canvas(bmp)
        val dk = dark(id)
        if (dk != null) {
            c.drawBitmap(dk, 0f, 0f, null)
            c.drawBitmap(dk, (pad * 2).toFloat(), 0f, null)
            c.drawBitmap(dk, 0f, (pad * 2).toFloat(), null)
            c.drawBitmap(dk, (pad * 2).toFloat(), (pad * 2).toFloat(), null)
        }
        c.drawBitmap(src, pad.toFloat(), pad.toFloat(), null)
        val p = Paint()
        p.color = color
        p.alpha = 128
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        tintedCache[key] = bmp
        return bmp
    }

    /** Draws a sprite centered at (cx, cy) with given width; height follows the aspect ratio. */
    fun draw(c: Canvas, id: String, cx: Float, cy: Float, width: Float, angleDeg: Float = 0f, alpha: Int = 255, flash: Boolean = false, tint: Int? = null, widthOnly: Boolean = true, height: Float = 0f) {
        val src = sources[id] ?: return
        val bmp = when {
            flash -> silhouette(id) ?: src
            tint != null -> tinted(id, tint) ?: src
            else -> src
        }
        val h = if (height > 0f) height else width * bmp.height / bmp.width
        paint.alpha = alpha.coerceIn(0, 255)
        if (angleDeg != 0f) {
            c.save()
            c.translate(cx, cy)
            c.rotate(angleDeg)
            dst.set(-width / 2f, -h / 2f, width / 2f, h / 2f)
            c.drawBitmap(bmp, null, dst, paint)
            c.restore()
        } else {
            dst.set(cx - width / 2f, cy - h / 2f, cx + width / 2f, cy + h / 2f)
            c.drawBitmap(bmp, null, dst, paint)
        }
    }

    companion object {
        val IDS = listOf("player", "chaser", "swarm", "shooter", "tank", "special", "boss1", "boss2")
    }
}
