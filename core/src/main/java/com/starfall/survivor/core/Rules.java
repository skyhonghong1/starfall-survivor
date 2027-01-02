package com.starfall.survivor.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 纯公式（GAME_SPEC 第四、七、十二、十三、十四节）。 */
public final class Rules {
    private Rules() {}

    public static boolean isBossWave(int w) {
        return w % 10 == 0;
    }

    public static boolean isMiniBossWave(int w) {
        return w % 5 == 0 && w % 10 != 0;
    }

    public static float waveDuration(int w) {
        return isBossWave(w) ? 65 : Math.min(22 + .6f * w, 34);
    }

    public static float waveHp(int w) {
        return w <= 20 ? 1 + .13f * (w - 1) : (float) (3.47 * Math.pow(1.18, w - 20));
    }

    public static float waveDamage(int w) {
        return w <= 20 ? 1 + .04f * w : (float) (1.8 * Math.pow(1.1, w - 20));
    }

    public static float spawnInterval(int w, Data.Difficulty d, boolean enraged) {
        double base = Math.max(.12, 1.05 - .028 * w);
        if (w >= 21) base *= Math.max(.4, Math.pow(.96, w - 20));
        double v = base / d.spawn;
        if (isBossWave(w)) v *= 1.65;
        if (enraged) v *= .65;
        return (float) v;
    }

    public static int batchSize(int w, Random r) {
        int n = Math.min(4, 1 + w / 9);
        if (w >= 12 && r.nextFloat() < .3f) n++;
        return Math.min(5, n);
    }

    public static float eliteChance(int w) {
        return w < 6 ? 0 : Math.min(.13f, .025f + .003f * w);
    }

    public static float speedMultiplier(int w) {
        return 1 + Math.min(.35f, .009f * w);
    }

    public static List<Data.Kind> availableKinds(int w) {
        List<Data.Kind> list = new ArrayList<>();
        for (Data.Kind k : Data.Kind.values()) if (!k.isBoss() && w >= k.firstWave) list.add(k);
        return list;
    }

    public static Data.Kind miniBossKind(int w) {
        Data.Kind[] cycle = {Data.Kind.TANK, Data.Kind.CHARGER, Data.Kind.SPLITTER};
        return cycle[(w / 5) % 3];
    }

    public static Data.Kind bossKind(int w) {
        return w % 20 == 0 ? Data.Kind.MOTHER : Data.Kind.WARLORD;
    }

    public static int xpForLevel(int level) {
        return (int) Math.floor(10 + level * 5 + 1.5 * Math.pow(level, 1.35));
    }

    /** 偏移量沿用旧算法：强化 luck×0.35×0.08，商店 luck×0.08，宝箱 (luck+15)×0.08。 */
    public static int rarity(float roll0to100, float effectiveLuck) {
        float x = roll0to100 - effectiveLuck * .08f;
        return x < 2 ? 3 : x < 14 ? 2 : x < 43 ? 1 : 0;
    }

    public static int rollRarity(Random r, float effectiveLuck) {
        return rarity(r.nextFloat() * 100, effectiveLuck);
    }

    public static int weaponPrice(int weapon, int tier, int wave) {
        return Math.round((Data.WEAPONS[weapon].price + wave * 1.8f) * Data.TIER_PRICE[tier]);
    }

    public static int itemPrice(int rarity, int wave) {
        return Math.max(1, Math.round((18 + rarity * 17 + wave * 1.5f) * (1 + rarity * .1f)));
    }

    public static int recyclePrice(int weapon, int tier) {
        return Math.max(4, Math.round(Data.WEAPONS[weapon].price * Data.TIER_RECYCLE[tier]));
    }

    public static int rerollCost(int wave, int rerolls) {
        return 2 + wave + rerolls;
    }

    public static int waveSupply(float harvest, float economy) {
        return Math.max(0, Math.round(harvest * (1 + economy)));
    }

    public static int interest(int coins, float rate) {
        if (rate <= 0 || coins <= 0) return 0;
        return Math.min(50, (int) Math.floor(coins * (double) rate + 1e-4));
    }

    public static float armorFactor(float armor) {
        return armor >= 0 ? 100f / (100 + armor * 7) : 1 + (-armor) * .06f;
    }

    public static int shardValue(int xp, float reward) {
        return Math.max(1, Math.round(xp * reward));
    }
}
