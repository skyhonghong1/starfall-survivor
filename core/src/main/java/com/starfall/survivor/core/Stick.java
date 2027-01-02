package com.starfall.survivor.core;

public final class Stick {
    public static final float RADIUS = 52, DEAD = 6, TRAVEL = 40;

    public float cx, cy, kx, ky, vx, vy;
    public boolean active;
    private boolean follow;

    public void press(float x, float y, boolean fixed, float fixedX, float fixedY) {
        active = true;
        follow = !fixed;
        cx = fixed ? fixedX : x;
        cy = fixed ? fixedY : y;
        move(x, y);
    }

    public void move(float x, float y) {
        if (!active) return;
        float dx = x - cx, dy = y - cy;
        float d = (float) Math.hypot(dx, dy);
        if (follow && d > TRAVEL) {
            cx += dx / d * (d - TRAVEL);
            cy += dy / d * (d - TRAVEL);
            dx = x - cx;
            dy = y - cy;
            d = TRAVEL;
        }
        float reach = Math.min(d, TRAVEL);
        kx = d == 0 ? 0 : dx / d * reach;
        ky = d == 0 ? 0 : dy / d * reach;
        if (d <= DEAD) {
            vx = vy = 0;
            return;
        }
        float power = Math.min(1, (d - DEAD) / (TRAVEL - DEAD));
        vx = dx / d * power;
        vy = dy / d * power;
    }

    public void release() {
        active = false;
        vx = vy = kx = ky = 0;
    }
}
