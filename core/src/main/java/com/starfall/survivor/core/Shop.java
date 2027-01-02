package com.starfall.survivor.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 补给站（GAME_SPEC 第十节武器栏规则与第十四节）。锁定商品跨波保留在这里。 */
public final class Shop {
    public static final class Offer {
        public boolean weapon, sold, locked;
        public int index, tier, rarity, cost, slot;

        public String name() {
            return weapon ? Data.WEAPONS[index].name : Data.ITEMS[index].name;
        }
    }

    public enum Result { OK, SOLD, NO_MONEY, SLOTS_FULL, ALL_LOCKED }

    public static final String NO_MONEY_TEXT = "余额不足，请上转转";
    public static final String ALL_LOCKED_TEXT = "四个商品都已锁定，先解锁再刷新";
    public static final String FULL_TEXT = "武器栏已满，且没有完全相同的同阶武器可合成";

    public final Offer[] offers = new Offer[4];
    public int rerolls, wave;
    private final Random random;

    public Shop(Random random) {
        this.random = random;
    }

    public static boolean allCapped(Player p, Mod[] mods) {
        for (Mod m : mods) if (!p.capped(m.stat)) return false;
        return true;
    }

    Offer newOffer(Player p) {
        Offer o = new Offer();
        boolean weapon = random.nextFloat() < .42f;
        int rarity = Rules.rollRarity(random, p.get(Stat.LUCK));
        if (weapon) {
            o.weapon = true;
            o.index = random.nextInt(Data.WEAPONS.length);
            o.tier = Math.max(0, Math.min(3, rarity - (random.nextFloat() < .65f ? 1 : 0)));
            o.rarity = o.tier;
            o.cost = Rules.weaponPrice(o.index, o.tier, wave);
        } else {
            o.index = pickItem(p, rarity);
            o.rarity = Data.ITEMS[o.index].rarity;
            o.cost = Rules.itemPrice(o.rarity, wave);
        }
        return o;
    }

    int pickItem(Player p, int rarity) {
        List<Integer> pool = new ArrayList<>();
        for (int pass = 0; pass < 4 && pool.isEmpty(); pass++) {
            for (int i = 0; i < Data.ITEMS.length; i++) {
                Data.Item it = Data.ITEMS[i];
                boolean open = !allCapped(p, it.mods);
                boolean ok = pass == 0 ? it.rarity == rarity && open
                        : pass == 1 ? it.rarity == rarity
                        : pass == 2 ? open : true;
                if (ok) pool.add(i);
            }
        }
        return pool.get(random.nextInt(pool.size()));
    }

    /** 新一波的补给站：先放回锁定商品（优先原槽位），再补新品。 */
    public void restock(Player p, int completedWave) {
        wave = completedWave;
        rerolls = 0;
        List<Offer> carried = new ArrayList<>();
        for (Offer o : offers) if (o != null && o.locked && !o.sold) carried.add(o);
        Offer[] slots = place(carried);
        for (int i = 0; i < 4; i++) {
            if (slots[i] == null) {
                slots[i] = completedWave == 1 && i == 0 ? starterOffer(p) : newOffer(p);
            }
            slots[i].slot = i;
            offers[i] = slots[i];
        }
    }

    static Offer[] place(List<Offer> carried) {
        Offer[] slots = new Offer[4];
        for (Offer o : carried) {
            int i = o.slot;
            if (i < 0 || i > 3 || slots[i] != null) {
                i = 0;
                while (i < 4 && slots[i] != null) i++;
            }
            if (i < 4) slots[i] = o;
        }
        return slots;
    }

    private Offer starterOffer(Player p) {
        Offer o = new Offer();
        o.weapon = true;
        o.index = random.nextInt(Data.WEAPONS.length);
        o.cost = Math.max(0, Math.min(10, Math.min(Data.WEAPONS[o.index].price, p.coins)));
        return o;
    }

    public int rerollCost() {
        return Rules.rerollCost(wave, rerolls);
    }

    public Result reroll(Player p) {
        boolean allLocked = true;
        for (Offer o : offers) allLocked &= o.locked && !o.sold;
        if (allLocked) return Result.ALL_LOCKED;
        int cost = rerollCost();
        if (p.coins < cost) return Result.NO_MONEY;
        p.coins -= cost;
        rerolls++;
        for (int i = 0; i < 4; i++) {
            if (!offers[i].locked || offers[i].sold) {
                offers[i] = newOffer(p);
                offers[i].slot = i;
            }
        }
        return Result.OK;
    }

    /** 返回 false 表示已售出、不能锁定。 */
    public boolean toggleLock(int i) {
        if (offers[i].sold) return false;
        offers[i].locked = !offers[i].locked;
        return true;
    }

    public Result buy(Player p, int i, Feed feed) {
        Offer o = offers[i];
        if (o.sold) return Result.SOLD;
        if (p.coins < o.cost) return Result.NO_MONEY;
        if (o.weapon) {
            if (p.weapons.size() < 6) {
                p.weapons.add(new WeaponSlot(o.index, o.tier));
                feed.toast("已装备武器：" + Data.WEAPONS[o.index].name + " " + Fmt.tier(o.tier));
            } else {
                int match = find(p, o.index, o.tier, -1);
                if (match < 0 || o.tier >= 3) return Result.SLOTS_FULL;
                p.weapons.get(match).tier++;
                feed.toast("武器栏已满，自动合成：" + p.weapons.get(match).title());
            }
        } else {
            Data.Item it = Data.ITEMS[o.index];
            p.apply(it.mods);
            p.itemCount++;
            feed.toast("获得道具：" + it.name);
        }
        p.coins -= o.cost;
        o.sold = true;
        o.locked = false;
        return Result.OK;
    }

    private static int find(Player p, int weapon, int tier, int except) {
        for (int i = 0; i < p.weapons.size(); i++) {
            WeaponSlot w = p.weapons.get(i);
            if (i != except && w.weapon == weapon && w.tier == tier) return i;
        }
        return -1;
    }

    public static boolean canMerge(Player p, int i) {
        WeaponSlot w = p.weapons.get(i);
        return w.tier < 3 && find(p, w.weapon, w.tier, i) >= 0;
    }

    public static boolean merge(Player p, int i, Feed feed) {
        if (i < 0 || i >= p.weapons.size() || !canMerge(p, i)) return false;
        WeaponSlot w = p.weapons.get(i);
        int other = find(p, w.weapon, w.tier, i);
        w.tier++;
        p.weapons.remove(other);
        feed.toast("合成成功：" + w.title());
        return true;
    }

    public static boolean recycle(Player p, int i, Feed feed) {
        if (i < 0 || i >= p.weapons.size()) return false;
        if (p.weapons.size() <= 1) {
            feed.toast("至少保留一把武器", true);
            return false;
        }
        WeaponSlot w = p.weapons.remove(i);
        int value = Rules.recyclePrice(w.weapon, w.tier);
        p.coins += value;
        feed.toast("回收" + w.title() + "，获得 " + value + " 星屑");
        return true;
    }
}
