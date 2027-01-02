package com.starfall.survivor.core;

import java.util.ArrayList;
import java.util.List;

/** 提示条与飘字。 */
public final class Feed {
    public static final float TOAST_TIME = 1.7f, ACQUIRED_TIME = 1.8f;

    public static final class Toast {
        public final String text;
        public final boolean error;
        public float age;

        Toast(String text, boolean error) {
            this.text = text;
            this.error = error;
        }
    }

    public enum Tone { DAMAGE, CRIT, HEAL, DODGE, HURT }

    public static final class Text {
        public float x, y, age;
        public String text;
        public Tone tone;
        public int count = 1;
        String key;

        public String display() {
            return count > 1 ? text + " ×" + count : text;
        }
    }

    public final List<Toast> toasts = new ArrayList<>();
    public final List<Text> texts = new ArrayList<>();
    public String acquired;
    public float acquiredAge;

    public void toast(String text, boolean error) {
        toasts.add(new Toast(text, error));
        while (toasts.size() > 4) toasts.remove(0);
    }

    public void toast(String text) {
        toast(text, false);
    }

    public void acquired(String name) {
        acquired = name;
        acquiredAge = 0;
    }

    /** 短时间内位置接近的相同文字合并。 */
    public void text(float x, float y, String s, Tone tone) {
        for (Text t : texts) {
            if (t.age < .18f && t.tone == tone && t.key.equals(s) && Math.abs(t.x - x) < 30 && Math.abs(t.y - y) < 40) {
                t.count++;
                t.age = 0;
                return;
            }
        }
        Text t = new Text();
        t.x = x;
        t.y = y;
        t.text = s;
        t.key = s;
        t.tone = tone;
        texts.add(t);
        if (texts.size() > 80) texts.remove(0);
    }

    public void update(float dt) {
        for (int i = toasts.size() - 1; i >= 0; i--) {
            toasts.get(i).age += dt;
            if (toasts.get(i).age >= TOAST_TIME) toasts.remove(i);
        }
        if (acquired != null) {
            acquiredAge += dt;
            if (acquiredAge >= ACQUIRED_TIME) acquired = null;
        }
    }

    public void updateTexts(float dt) {
        for (int i = texts.size() - 1; i >= 0; i--) {
            Text t = texts.get(i);
            t.age += dt;
            t.y -= 34 * dt;
            if (t.age > .8f) texts.remove(i);
        }
    }

    public void clear() {
        toasts.clear();
        texts.clear();
        acquired = null;
    }
}
