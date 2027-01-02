package com.starfall.survivor;

import com.starfall.survivor.core.Stat;

/** 线性图标（32×32 设计格）。 */
final class Icons {
    private Icons() {}

    private static final float[][][] WEAPONS = {
        {{4, 10, 22, 10, 26, 13, 26, 17, 17, 17, 14, 26, 8, 26, 10, 17, 4, 17, 4, 10}},
        {{3, 10, 25, 10, 25, 17, 19, 17, 19, 25, 14, 25, 14, 17, 9, 17, 7, 23, 3, 23, 3, 10}},
        {{3, 11, 22, 11}, {3, 17, 22, 17}, {24, 9, 29, 5}, {24, 14, 30, 14}, {24, 19, 29, 23}},
        {{2, 15, 30, 15}, {8, 11, 20, 11, 20, 19, 8, 19, 8, 11}, {23, 11, 23, 19}},
        {{27, 5, 18, 7, 11, 18, 14, 21, 25, 14, 27, 5}, {11, 18, 5, 20, 9, 23, 12, 27, 14, 21}},
        {{16, 3, 19, 10, 25, 16, 25, 23, 20, 28, 12, 28, 7, 23, 7, 16, 12, 10, 14, 15, 17, 13, 16, 3}},
        {{18, 3, 7, 18, 15, 18, 13, 29, 25, 13, 17, 13, 18, 3}},
        {{6, 28, 20, 12}, {24, 2, 26, 8, 31, 10, 26, 12, 24, 17, 22, 12, 17, 10, 22, 8, 24, 2}},
        {{4, 28, 22, 10}, {18, 6, 29, 3, 26, 14, 18, 6}},
        {{8, 29, 22, 8}, {13, 6, 20, 2, 27, 8, 28, 16, 20, 14, 13, 6}},
        {{16, 4, 25, 8, 28, 16, 25, 23, 24, 15, 20, 11, 14, 12, 16, 4}, {16, 28, 7, 24, 4, 16, 7, 9, 8, 17, 12, 21, 18, 20, 16, 28}},
        {{16, 3, 19, 9, 26, 7, 24, 13, 30, 16, 24, 19, 26, 25, 19, 23, 16, 29, 13, 23, 6, 25, 8, 19, 2, 16, 8, 13, 6, 7, 13, 9, 16, 3}},
    };

    static void weapon(Painter p, int index, float x, float y, float size, int color) {
        draw(p, WEAPONS[index], x, y, size, color);
    }

    private static void draw(Painter p, float[][] strokes, float x, float y, float size, int color) {
        float k = size / 32;
        for (float[] s : strokes) {
            float[] t = new float[s.length];
            for (int i = 0; i < s.length; i += 2) {
                t[i] = x - size / 2 + s[i] * k;
                t[i + 1] = y - size / 2 + s[i + 1] * k;
            }
            p.poly(t, color, 2 * k, false, false);
        }
    }

    /** 道具与强化按首个属性归类：盾、心、剑、翼、星。 */
    static void stat(Painter p, Stat s, float x, float y, float size, int color) {
        float[][] g;
        switch (s) {
            case ARMOR:
            case SHIELD:
            case DODGE:
                g = new float[][] {{16, 3, 27, 8, 25, 22, 16, 29, 7, 22, 5, 8, 16, 3}};
                break;
            case MAX_HP:
            case REGEN:
            case LIFESTEAL:
                g = new float[][] {{16, 28, 4, 15, 4, 8, 10, 5, 16, 10, 22, 5, 28, 8, 28, 15, 16, 28}};
                break;
            case DAMAGE:
            case CRIT:
            case EXECUTE:
            case BOSS_DAMAGE:
            case PIERCE:
                g = new float[][] {{6, 26, 24, 8}, {18, 5, 27, 5, 27, 14}, {7, 19, 13, 25}};
                break;
            case ATTACK_SPEED:
            case SPEED:
            case RANGE:
                g = new float[][] {{6, 7, 15, 16, 6, 25}, {17, 7, 26, 16, 17, 25}};
                break;
            case ORBIT:
            case CHAIN:
            case EXTRA_PROJECTILES:
                g = new float[][] {{16, 3, 20, 7, 16, 11, 12, 7, 16, 3}, {7, 19, 11, 23, 7, 27, 3, 23, 7, 19},
                        {25, 19, 29, 23, 25, 27, 21, 23, 25, 19}};
                break;
            default:
                g = new float[][] {{16, 3, 26, 16, 16, 29, 6, 16, 16, 3}, {6, 16, 26, 16}};
        }
        draw(p, g, x, y, size, color);
    }

    static void gear(Painter p, float x, float y, float size, int color) {
        float k = size / 32;
        p.ring(x, y, 6 * k, 2.4f * k, color);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            p.line(x + (float) Math.cos(a) * 9 * k, y + (float) Math.sin(a) * 9 * k,
                    x + (float) Math.cos(a) * 13 * k, y + (float) Math.sin(a) * 13 * k, 2.8f * k, color);
        }
    }

    static void pause(Painter p, float x, float y, int color) {
        p.rect(x - 7, y - 9, 4, 18, color);
        p.rect(x + 3, y - 9, 4, 18, color);
    }

    static void lock(Painter p, float x, float y, int color) {
        p.frame(x - 8, y - 2, 16, 12, 2, color);
        p.poly(new float[] {x - 5, y - 2, x - 5, y - 8, x - 2, y - 11, x + 2, y - 11, x + 5, y - 8, x + 5, y - 2},
                color, 2, false, false);
    }
}
