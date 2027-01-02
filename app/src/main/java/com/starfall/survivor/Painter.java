package com.starfall.survivor;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/** Canvas 基本图形：切角晶面、文字、图片。坐标均为界面虚拟像素。 */
final class Painter {
    static final int LEFT = 0, CENTER = 1, RIGHT = 2;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    private final Typeface regular, bold;
    Canvas canvas;

    Painter(Typeface regular, Typeface bold) {
        this.regular = regular;
        this.bold = bold;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
    }

    void rect(float x, float y, float w, float h, int color) {
        fill.setColor(color);
        canvas.drawRect(x, y, x + w, y + h, fill);
    }

    /** 切掉左上与右下角。 */
    void facet(float x, float y, float w, float h, float cut, int color) {
        path.reset();
        path.moveTo(x + cut, y);
        path.lineTo(x + w, y);
        path.lineTo(x + w, y + h - cut);
        path.lineTo(x + w - cut, y + h);
        path.lineTo(x, y + h);
        path.lineTo(x, y + cut);
        path.close();
        fill.setColor(color);
        canvas.drawPath(path, fill);
    }

    void frame(float x, float y, float w, float h, float width, int color) {
        line.setColor(color);
        line.setStrokeWidth(width);
        canvas.drawRect(x, y, x + w, y + h, line);
    }

    void line(float x1, float y1, float x2, float y2, float width, int color) {
        line.setColor(color);
        line.setStrokeWidth(width);
        canvas.drawLine(x1, y1, x2, y2, line);
    }

    void circle(float x, float y, float r, int color) {
        fill.setColor(color);
        canvas.drawCircle(x, y, r, fill);
    }

    void ring(float x, float y, float r, float width, int color) {
        line.setColor(color);
        line.setStrokeWidth(width);
        canvas.drawCircle(x, y, r, line);
    }

    void arc(float x, float y, float r, float startDegrees, float sweepDegrees, int color) {
        box.set(x - r, y - r, x + r, y + r);
        fill.setColor(color);
        canvas.drawArc(box, startDegrees, sweepDegrees, true, fill);
    }

    /** points 为 x0,y0,x1,y1…；filled 时闭合填充，否则描边。 */
    void poly(float[] points, int color, float width, boolean filled, boolean closed) {
        path.reset();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i + 1 < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        if (closed || filled) path.close();
        if (filled) {
            fill.setColor(color);
            canvas.drawPath(path, fill);
        } else {
            line.setColor(color);
            line.setStrokeWidth(width);
            canvas.drawPath(path, line);
        }
    }

    void diamond(float x, float y, float r, int color) {
        poly(new float[] {x, y - r, x + r, y, x, y + r, x - r, y}, color, 0, true, true);
    }

    private void font(float size, boolean heavy) {
        ink.setTypeface(heavy ? bold : regular);
        ink.setTextSize(size);
    }

    float width(String s, float size, boolean heavy) {
        font(size, heavy);
        return ink.measureText(s);
    }

    /** y 为文字视觉中线。 */
    void text(String s, float x, float y, float size, int color, int align, boolean heavy) {
        font(size, heavy);
        ink.setColor(color);
        float w = align == LEFT ? 0 : ink.measureText(s);
        float left = align == LEFT ? x : align == CENTER ? x - w / 2 : x - w;
        canvas.drawText(s, left, y + size * .36f, ink);
    }

    /** 超宽时缩小字号。 */
    void fit(String s, float x, float y, float max, float size, int color, int align, boolean heavy) {
        float w = width(s, size, heavy);
        text(s, x, y, w > max ? size * max / w : size, color, align, heavy);
    }

    List<String> lines(String s, float max, float size) {
        font(size, false);
        List<String> out = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\n' || row.length() > 0 && ink.measureText(row.toString() + c) > max) {
                out.add(row.toString());
                row.setLength(0);
                if (c == '\n') continue;
            }
            row.append(c);
        }
        if (row.length() > 0) out.add(row.toString());
        return out;
    }

    /** 返回最后一行之后的 y。 */
    float paragraph(String s, float x, float y, float max, float size, int color, int align) {
        for (String row : lines(s, max, size)) {
            text(row, x, y, size, color, align, false);
            y += size * 1.45f;
        }
        return y;
    }

    void bitmap(Bitmap b, float x, float y, float w, float h, float alpha) {
        if (b == null) return;
        image.setAlpha(Math.round(alpha * 255));
        box.set(x, y, x + w, y + h);
        canvas.drawBitmap(b, null, box, image);
    }

    /** 居中放入 size×size 的框内并保持比例。 */
    void sprite(Bitmap b, float cx, float cy, float size, float alpha) {
        if (b == null) return;
        float k = size / Math.max(b.getWidth(), b.getHeight());
        bitmap(b, cx - b.getWidth() * k / 2, cy - b.getHeight() * k / 2, b.getWidth() * k, b.getHeight() * k, alpha);
    }
}
