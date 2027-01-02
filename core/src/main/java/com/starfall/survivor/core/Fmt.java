package com.starfall.survivor.core;

import java.util.Locale;

public final class Fmt {
    private Fmt() {}

    /** 最多一位小数，整数不带小数点。 */
    public static String number(float v) {
        float r = Math.round(v * 10) / 10f;
        if (r == Math.round(r)) return Integer.toString(Math.round(r));
        return String.format(Locale.ROOT, "%.1f", r);
    }

    public static String time(float seconds) {
        int s = (int) seconds;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    public static String tier(int t) {
        return new String[] {"Ⅰ", "Ⅱ", "Ⅲ", "Ⅳ"}[t];
    }
}
