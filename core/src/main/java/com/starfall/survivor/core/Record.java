package com.starfall.survivor.core;

import java.util.HashMap;
import java.util.Map;

/** 最佳记录：波次更高或首次通关时更新；“已通关”一旦获得就保留。 */
public final class Record {
    public int wave, kills;
    public float time;
    public boolean cleared;

    public boolean submit(int newWave, int newKills, float newTime, boolean newCleared) {
        if (newWave <= wave && !(newCleared && !cleared)) return false;
        wave = newWave;
        kills = newKills;
        time = newTime;
        cleared |= newCleared;
        return true;
    }

    public String summary() {
        if (wave == 0) return "最佳：尚未出战";
        return "最佳：第 " + wave + " 波 · " + kills + " 击杀" + (cleared ? " · 已通关" : "");
    }

    public Map<String, String> save() {
        Map<String, String> m = new HashMap<>();
        m.put("wave", Integer.toString(wave));
        m.put("kills", Integer.toString(kills));
        m.put("time", Float.toString(time));
        m.put("cleared", Boolean.toString(cleared));
        return m;
    }

    public void load(Map<String, String> m) {
        try {
            wave = Integer.parseInt(m.getOrDefault("wave", "0"));
            kills = Integer.parseInt(m.getOrDefault("kills", "0"));
            time = Float.parseFloat(m.getOrDefault("time", "0"));
        } catch (NumberFormatException e) {
            wave = kills = 0;
            time = 0;
        }
        cleared = Boolean.parseBoolean(m.get("cleared"));
    }
}
