package com.starfall.survivor.core;

import java.util.HashMap;
import java.util.Map;

public final class Settings {
    public enum Fx { HIGH, MEDIUM, LOW }

    public float sfxVolume = .45f, musicVolume = .4f;
    public boolean sfxMuted, musicMuted, shake = true, vibrate = true, fixedStick;
    public Fx fx = Fx.HIGH;
    /** 固定摇杆位置占安全区宽高的比例；负数表示默认位置。 */
    public float stickX = -1, stickY = -1;
    /** 系统“减少动态效果”，运行时读取，不持久化。 */
    public boolean reducedMotion;

    public boolean hitStopAllowed() {
        return shake && fx != Fx.LOW && !reducedMotion;
    }

    public float stickRatioX() {
        return stickX < 0 ? .095f : stickX;
    }

    public float stickRatioY() {
        return stickY < 0 ? .80f : stickY;
    }

    public Map<String, String> save() {
        Map<String, String> m = new HashMap<>();
        m.put("sfxVolume", Float.toString(sfxVolume));
        m.put("musicVolume", Float.toString(musicVolume));
        m.put("sfxMuted", Boolean.toString(sfxMuted));
        m.put("musicMuted", Boolean.toString(musicMuted));
        m.put("shake", Boolean.toString(shake));
        m.put("vibrate", Boolean.toString(vibrate));
        m.put("fixedStick", Boolean.toString(fixedStick));
        m.put("fx", fx.name());
        m.put("stickX", Float.toString(stickX));
        m.put("stickY", Float.toString(stickY));
        return m;
    }

    public void load(Map<String, String> m) {
        sfxVolume = number(m, "sfxVolume", sfxVolume);
        musicVolume = number(m, "musicVolume", musicVolume);
        sfxMuted = flag(m, "sfxMuted", sfxMuted);
        musicMuted = flag(m, "musicMuted", musicMuted);
        shake = flag(m, "shake", shake);
        vibrate = flag(m, "vibrate", vibrate);
        fixedStick = flag(m, "fixedStick", fixedStick);
        stickX = number(m, "stickX", stickX);
        stickY = number(m, "stickY", stickY);
        for (Fx f : Fx.values()) if (f.name().equals(m.get("fx"))) fx = f;
    }

    private static float number(Map<String, String> m, String key, float fallback) {
        try {
            String v = m.get(key);
            return v == null ? fallback : Float.parseFloat(v);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean flag(Map<String, String> m, String key, boolean fallback) {
        String v = m.get(key);
        return v == null ? fallback : Boolean.parseBoolean(v);
    }
}
