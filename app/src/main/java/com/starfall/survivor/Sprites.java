package com.starfall.survivor;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;

import java.util.HashMap;
import java.util.Map;

/** 8 张原版精灵图与着色缓存（SRC_ATOP，50% 透明度）。 */
final class Sprites {
    static final String[] NAMES = {"player", "chaser", "swarm", "shooter", "tank", "special", "boss1", "boss2"};

    private final Map<String, Bitmap> base = new HashMap<>();
    private final Map<String, Bitmap> tinted = new HashMap<>();

    void put(String name, Bitmap b) {
        base.put(name, b);
    }

    Bitmap get(String name, int color) {
        String key = name + color;
        Bitmap cached = tinted.get(key);
        if (cached != null) return cached;
        Bitmap src = base.get(name);
        if (src == null) return null;
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawBitmap(src, 0, 0, null);
        Paint p = new Paint();
        p.setColor((color & 0xFFFFFF) | 0x80000000);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        c.drawRect(0, 0, src.getWidth(), src.getHeight(), p);
        tinted.put(key, out);
        return out;
    }
}
