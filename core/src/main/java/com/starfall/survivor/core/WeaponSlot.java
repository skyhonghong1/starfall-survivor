package com.starfall.survivor.core;

public final class WeaponSlot {
    private static int nextUid = 1;

    public final int weapon, uid;
    public int tier;
    public float cooldown, angle;

    public WeaponSlot(int weapon, int tier) {
        this.weapon = weapon;
        this.tier = tier;
        this.uid = nextUid++;
    }

    public Data.Weapon def() {
        return Data.WEAPONS[weapon];
    }

    public String title() {
        return def().name + " " + Fmt.tier(tier);
    }

    public float damage(Player p) {
        return def().damage * Data.TIER_DAMAGE[tier] * (1 + p.get(Stat.DAMAGE));
    }

    public float cooldownTime(Player p) {
        return Math.max(.055f, def().cooldown * Data.TIER_COOLDOWN[tier] / (1 + p.get(Stat.ATTACK_SPEED)));
    }

    public float range(Player p) {
        return def().range * (1 + p.get(Stat.RANGE));
    }

    public int orbitCount(Player p) {
        return def().orbit + tier + Math.round(p.get(Stat.ORBIT));
    }

    public int projectiles(Player p) {
        return def().pellets + Math.round(p.get(Stat.EXTRA_PROJECTILES));
    }

    public int pierce(Player p) {
        return def().pierce + Math.round(p.get(Stat.PIERCE));
    }

    public int chain(Player p) {
        return def().chain + Math.round(p.get(Stat.CHAIN));
    }
}
