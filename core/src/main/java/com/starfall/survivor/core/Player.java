package com.starfall.survivor.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class Player {
    public static final float RADIUS = 22, BASE_SPEED = 235;

    public final Data.Hero hero;
    private final float[] stats = new float[Stat.values().length];
    public float x, y, hp, invuln, aim;
    public int shield, level = 1, nextXp = 14, coins, pending, itemCount;
    public float xp;
    public final List<WeaponSlot> weapons = new ArrayList<>();

    public Player(Data.Hero hero) {
        this.hero = hero;
        set(Stat.MAX_HP, 110);
        set(Stat.CRIT, .05f);
        hp = 110;
        apply(hero.mods);
        hp = maxHp();
        weapons.add(new WeaponSlot(hero.weapon, 0));
    }

    public float get(Stat s) {
        return stats[s.ordinal()];
    }

    private void set(Stat s, float v) {
        stats[s.ordinal()] = Math.max(s.floor, Math.min(s.cap, v));
    }

    public float maxHp() {
        return get(Stat.MAX_HP);
    }

    public int shieldMax() {
        return Math.round(get(Stat.SHIELD));
    }

    public boolean capped(Stat s) {
        return s.hasCap() && get(s) >= s.cap - 1e-5f;
    }

    public void apply(Mod... mods) {
        for (Mod m : mods) {
            float before = get(m.stat);
            set(m.stat, before + m.value);
            if (m.stat == Stat.MAX_HP) {
                float gained = get(Stat.MAX_HP) - before;
                if (gained > 0) hp += gained;
                hp = Math.min(hp, maxHp());
            }
        }
    }

    public float moveSpeed() {
        return BASE_SPEED * (1 + get(Stat.SPEED));
    }

    public float pickupRadius() {
        return 115 * (1 + get(Stat.PICKUP));
    }

    public void heal(float amount) {
        hp = Math.min(maxHp(), hp + amount);
    }

    /** 经验累积并连续升级；返回升了几级。 */
    public int gainXp(float value) {
        xp += value * (1 + get(Stat.XP_GAIN));
        int ups = 0;
        while (xp >= nextXp) {
            xp -= nextXp;
            level++;
            pending++;
            ups++;
            nextXp = Rules.xpForLevel(level);
        }
        return ups;
    }

    /** 显示顺序：阶级高到低，同阶按基础伤害高到低。返回真实下标。 */
    public List<Integer> displayOrder() {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < weapons.size(); i++) order.add(i);
        Comparator<Integer> c = Comparator.comparingInt((Integer i) -> -weapons.get(i).tier)
                .thenComparingDouble(i -> -weapons.get(i).def().damage);
        order.sort(c);
        return order;
    }
}
