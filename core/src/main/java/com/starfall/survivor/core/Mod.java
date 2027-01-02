package com.starfall.survivor.core;

public final class Mod {
    public final Stat stat;
    public final float value;

    public Mod(Stat stat, float value) {
        this.stat = stat;
        this.value = value;
    }

    public String text() {
        String sign = value >= 0 ? "+" : "−";
        float v = Math.abs(value);
        if (stat.percent) return stat.label + " " + sign + Fmt.number(v * 100) + "%";
        return stat.label + " " + sign + Fmt.number(v);
    }

    public static String describe(Mod[] mods) {
        StringBuilder b = new StringBuilder();
        for (Mod m : mods) {
            if (b.length() > 0) b.append("，");
            b.append(m.text());
        }
        return b.toString();
    }
}
