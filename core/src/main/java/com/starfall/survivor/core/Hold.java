package com.starfall.survivor.core;

/** 长按确认（跳过商店 600 毫秒，松手取消）。 */
public final class Hold {
    public static final float SECONDS = .6f;
    private float held;
    private boolean down, fired;

    public void press() {
        down = true;
        fired = false;
        held = 0;
    }

    /** 返回 true 表示松手前未触发（短按）。 */
    public boolean release() {
        boolean tapped = down && !fired;
        down = false;
        held = 0;
        return tapped;
    }

    /** 达到时长时只返回一次 true。 */
    public boolean update(float dt) {
        if (!down || fired) return false;
        held += dt;
        if (held < SECONDS - 1e-4f) return false;
        fired = true;
        return true;
    }

    public float progress() {
        return down ? Math.min(1, held / SECONDS) : 0;
    }
}
