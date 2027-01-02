package com.starfall.survivor;

/** design/tokens.json 的颜色。 */
final class Theme {
    private Theme() {}

    static final int VOID = 0xFF15132C, FIELD = 0xFF1B1938, HULL = 0xFF25224A, RAISED = 0xFF312D5E,
            LINE = 0xFF4D4885, INK = 0xFFF3F0FF, DIM = 0xFFACA8D4, DUST = 0xFFFFC857, ON_DUST = 0xFF231A00,
            SIGNAL = 0xFF63E6E2, ON_SIGNAL = 0xFF062523, HIT = 0xFFFF5D6C, OK = 0xFF7EE0A0,
            DANGER = 0xFF5C2540, ON_DANGER = 0xFFFFD5DA, TRACK = 0xFF0D0C1E, VEIL = 0xDB0C0A1C;
    static final int[] RARITY = {0xFFB9BED6, 0xFF5AA9FF, 0xFFC08BFF, 0xFFFF8A3D};

    static int alpha(int color, float a) {
        return (Math.round(Math.max(0, Math.min(1, a)) * (color >>> 24)) << 24) | (color & 0xFFFFFF);
    }
}
