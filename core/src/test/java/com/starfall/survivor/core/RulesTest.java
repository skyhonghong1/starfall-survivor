package com.starfall.survivor.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RulesTest {
    private static final float EPS = .001f;

    @Test
    public void waveMultipliers() {
        assertEquals(1f, Rules.waveHp(1), EPS);
        assertEquals(3.47f, Rules.waveHp(20), EPS);
        assertEquals(3.47f * 1.18f, Rules.waveHp(21), EPS);
        assertEquals(1.04f, Rules.waveDamage(1), EPS);
        assertEquals(1.8f, Rules.waveDamage(20), EPS);
        assertEquals(1.8f * 1.21f, Rules.waveDamage(22), EPS);
        assertEquals(22.6f, Rules.waveDuration(1), EPS);
        assertEquals(34f, Rules.waveDuration(25), EPS);
        assertEquals(65f, Rules.waveDuration(30), EPS);
    }

    @Test
    public void spawnInterval() {
        Data.Difficulty normal = Data.DIFFICULTIES[1];
        assertEquals(1.022f, Rules.spawnInterval(1, normal, false), EPS);
        assertEquals(.77f * 1.65f, Rules.spawnInterval(10, normal, false), EPS);
        assertEquals(.77f * 1.65f * .65f, Rules.spawnInterval(10, normal, true), EPS);
        assertEquals(1.022f / 1.3f, Rules.spawnInterval(1, Data.DIFFICULTIES[2], false), EPS);
        assertEquals((1.05f - .028f * 21) * .96f, Rules.spawnInterval(21, normal, false), EPS);
    }

    @Test
    public void prices() {
        assertEquals(24, Rules.weaponPrice(0, 0, 1));
        assertEquals(Math.round((22 + 9f) * 2.8f), Rules.weaponPrice(0, 2, 5));
        assertEquals(20, Rules.itemPrice(0, 1));
        assertEquals(Math.round((18 + 51 + 15) * 1.3f), Rules.itemPrice(3, 10));
        assertEquals(8, Rules.recyclePrice(0, 0));
        assertEquals(86, Rules.recyclePrice(4, 3));
        assertEquals(12, Rules.rerollCost(7, 3));
    }

    @Test
    public void rarityThresholdsAndLuckOffsets() {
        assertEquals(3, Rules.rarity(1.9f, 0));
        assertEquals(2, Rules.rarity(2f, 0));
        assertEquals(1, Rules.rarity(14f, 0));
        assertEquals(0, Rules.rarity(43f, 0));
        assertEquals(3, Rules.rarity(7.9f, 75));
        assertEquals(2, Rules.rarity(7.9f, 75 * .35f));
    }

    @Test
    public void xpCurveAndEconomy() {
        assertEquals((int) Math.floor(10 + 10 + 1.5 * Math.pow(2, 1.35)), Rules.xpForLevel(2));
        assertEquals(10, Rules.waveSupply(9, .15f));
        assertEquals(0, Rules.waveSupply(0, .5f));
        assertEquals(8, Rules.interest(100, .08f));
        assertEquals(50, Rules.interest(5000, .08f));
        assertEquals(0, Rules.interest(0, .08f));
    }

    @Test
    public void miniAndBossSchedule() {
        assertEquals(Data.Kind.CHARGER, Rules.miniBossKind(5));
        assertEquals(Data.Kind.TANK, Rules.miniBossKind(15));
        assertEquals(Data.Kind.SPLITTER, Rules.miniBossKind(25));
        assertEquals(Data.Kind.WARLORD, Rules.bossKind(10));
        assertEquals(Data.Kind.MOTHER, Rules.bossKind(20));
        assertEquals(Data.Kind.WARLORD, Rules.bossKind(30));
    }

    @Test
    public void spawnOrderAndContentCounts() {
        assertEquals(2, Rules.availableKinds(1).size());
        assertEquals(10, Rules.availableKinds(9).size());
        assertEquals(6, Data.HEROES.length);
        assertEquals(12, Data.WEAPONS.length);
        assertEquals(42, Data.ITEMS.length);
        assertEquals(23, Data.UPGRADES.length);
        assertTrue(Rules.eliteChance(5) == 0 && Rules.eliteChance(6) > 0);
        assertEquals(.13f, Rules.eliteChance(99), EPS);
    }
}
