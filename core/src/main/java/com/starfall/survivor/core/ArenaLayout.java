package com.starfall.survivor.core;

/** 场地保持 16:9 居中，两翼至少 72；过窄时场地铺满、控件叠加。单位为界面虚拟像素。 */
public final class ArenaLayout {
    public static final float MIN_WING = 72, OVERLAY_BELOW = .36f;

    public final float scale, x, y;
    public final boolean overlay;

    public ArenaLayout(float width, float height) {
        float s = Math.min(height / Game.H, (width - 2 * MIN_WING) / Game.W);
        overlay = s < OVERLAY_BELOW;
        if (overlay) s = Math.min(height / Game.H, width / Game.W);
        scale = s;
        x = (width - Game.W * s) / 2;
        y = (height - Game.H * s) / 2;
    }
}
