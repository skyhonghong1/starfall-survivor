package com.starfall.survivor.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Random;
import org.junit.Test;

public class ShopTest {
    private static Shop shop(Player p, int wave) {
        Shop s = new Shop(new Random(5));
        s.restock(p, wave);
        return s;
    }

    private static Shop.Offer weapon(int index, int tier, int cost) {
        Shop.Offer o = new Shop.Offer();
        o.weapon = true;
        o.index = index;
        o.tier = tier;
        o.cost = cost;
        return o;
    }

    @Test
    public void firstShopStarterWeaponIsAffordable() {
        for (int coins : new int[] {0, 7, 500}) {
            Player p = new Player(Data.HEROES[0]);
            p.coins = coins;
            Shop s = shop(p, 1);
            Shop.Offer o = s.offers[0];
            assertTrue(o.weapon);
            assertEquals(0, o.tier);
            assertEquals(Math.min(10, Math.min(Data.WEAPONS[o.index].price, coins)), o.cost);
        }
    }

    @Test
    public void rerollCostGrowsAndAllLockedBlocks() {
        Player p = new Player(Data.HEROES[0]);
        p.coins = 100;
        Shop s = shop(p, 3);
        assertEquals(5, s.rerollCost());
        assertEquals(Shop.Result.OK, s.reroll(p));
        assertEquals(6, s.rerollCost());
        assertEquals(95, p.coins);
        for (int i = 0; i < 4; i++) s.toggleLock(i);
        assertEquals(Shop.Result.ALL_LOCKED, s.reroll(p));
        assertEquals(95, p.coins);
        s.toggleLock(0);
        p.coins = 0;
        assertEquals(Shop.Result.NO_MONEY, s.reroll(p));
    }

    @Test
    public void lockedOffersSurviveRerollAndNextWaveInSameSlot() {
        Player p = new Player(Data.HEROES[0]);
        p.coins = 1000;
        Shop s = shop(p, 2);
        Shop.Offer kept = s.offers[2];
        s.toggleLock(2);
        s.reroll(p);
        assertTrue(s.offers[2] == kept);
        s.restock(p, 3);
        assertTrue(s.offers[2] == kept && kept.locked);
        s.buy(p, 2, new Feed());
        assertTrue(kept.sold);
        assertFalse(s.toggleLock(2));
        s.restock(p, 4);
        assertFalse(s.offers[2] == kept);
    }

    @Test
    public void occupiedSlotFallsToFirstEmpty() {
        Shop.Offer a = weapon(0, 0, 1), b = weapon(1, 0, 1);
        a.slot = b.slot = 2;
        Shop.Offer[] slots = Shop.place(java.util.Arrays.asList(a, b));
        assertTrue(slots[2] == a && slots[0] == b);
    }

    @Test
    public void buyingNeverAutoMergesUntilSlotsAreFull() {
        Player p = new Player(Data.HEROES[0]);
        p.coins = 1000;
        Shop s = shop(p, 2);
        s.offers[0] = weapon(0, 0, 10);
        assertEquals(Shop.Result.OK, s.buy(p, 0, new Feed()));
        assertEquals(2, p.weapons.size());
        assertEquals(Shop.Result.SOLD, s.buy(p, 0, new Feed()));
        assertTrue(Shop.canMerge(p, 0));
        assertTrue(Shop.merge(p, 0, new Feed()));
        assertEquals(1, p.weapons.size());
        assertEquals(1, p.weapons.get(0).tier);
        assertFalse(Shop.canMerge(p, 0));
    }

    @Test
    public void fullSlotsAutoMergeOrRefuse() {
        Player p = new Player(Data.HEROES[0]);
        for (int i = 1; i <= 5; i++) p.weapons.add(new WeaponSlot(i, i == 5 ? 3 : 0));
        p.coins = 100;
        Shop s = shop(p, 2);
        s.offers[0] = weapon(1, 0, 10);
        assertEquals(Shop.Result.OK, s.buy(p, 0, new Feed()));
        assertEquals(6, p.weapons.size());
        assertEquals(1, p.weapons.get(1).tier);
        s.offers[1] = weapon(9, 0, 10);
        assertEquals(Shop.Result.SLOTS_FULL, s.buy(p, 1, new Feed()));
        s.offers[2] = weapon(5, 3, 10);
        assertEquals("Ⅳ 阶不能再合成", Shop.Result.SLOTS_FULL, s.buy(p, 2, new Feed()));
        assertEquals(90, p.coins);
    }

    @Test
    public void noMoneyDoesNotCharge() {
        App app = new App(new Random(2));
        app.startRun();
        app.game.requestSkipShop();
        app.game.waveTime = .001f;
        app.game.player.invuln = 5;
        app.game.update(.016f, 0, 0);
        app.game.player.coins = 0;
        app.game.feed.clear();
        app.buy(1);
        assertFalse(app.game.shop.offers[1].sold);
        assertEquals("余额不足，请上转转", app.game.feed.toasts.get(0).text);
        assertTrue(app.game.feed.toasts.get(0).error);
    }

    @Test
    public void recycleKeepsLastWeapon() {
        Player p = new Player(Data.HEROES[0]);
        assertFalse(Shop.recycle(p, 0, new Feed()));
        p.weapons.add(new WeaponSlot(3, 1));
        assertTrue(Shop.recycle(p, 1, new Feed()));
        assertEquals(29, p.coins);
        assertEquals(1, p.weapons.size());
    }

    @Test
    public void weaponsSortByTierThenDamage() {
        Player p = new Player(Data.HEROES[0]);
        p.weapons.add(new WeaponSlot(1, 2));
        p.weapons.add(new WeaponSlot(3, 0));
        assertEquals(java.util.Arrays.asList(1, 2, 0), p.displayOrder());
    }

    @Test
    public void cappedOnlyUpgradesAndItemsAreFiltered() {
        Game g = new Game(0, 1, new Settings(), new Random(9));
        g.player.apply(new Mod(Stat.DODGE, 1), new Mod(Stat.CRIT, 1), new Mod(Stat.LIFESTEAL, 1),
                new Mod(Stat.EXECUTE, 1), new Mod(Stat.LUCK, 100));
        for (int i = 0; i < 300; i++) {
            g.rollChoices();
            assertEquals(3, g.choices.stream().distinct().count());
            for (int c : g.choices) assertFalse(Shop.allCapped(g.player, Data.UPGRADES[c].mods));
            int item = g.shop.pickItem(g.player, i % 4);
            assertFalse(Shop.allCapped(g.player, Data.ITEMS[item].mods));
        }
    }

    @Test
    public void statPanelHas23RowsWithGrades() {
        Player p = new Player(Data.HEROES[0]);
        java.util.List<StatPanel.Row> rows = StatPanel.rows(p);
        assertEquals(23, rows.size());
        int[] count = new int[3];
        for (StatPanel.Row r : rows) count[r.group]++;
        assertEquals(6, count[0]);
        assertEquals(11, count[1]);
        assertEquals(6, count[2]);
        p.apply(new Mod(Stat.DODGE, 1), new Mod(Stat.ARMOR, -2), new Mod(Stat.REGEN, 1.2f),
                new Mod(Stat.DAMAGE_TAKEN, .12f));
        rows = StatPanel.rows(p);
        assertEquals("125 +1.2/秒", rows.get(0).value);
        assertEquals(StatPanel.Grade.NEGATIVE, rows.get(2).grade);
        assertEquals("60%（已达上限）", rows.get(3).value);
        assertEquals(StatPanel.Grade.CAPPED, rows.get(3).grade);
        assertEquals(StatPanel.Grade.ZERO, rows.get(4).grade);
        assertEquals("+12%", rows.get(16).value);
        assertEquals(StatPanel.Grade.NEGATIVE, rows.get(16).grade);
    }
}
