package com.starfall.survivor.core;

import static com.starfall.survivor.core.Kit.dummy;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CombatTest {
    private static final float EPS = .01f;

    @Test
    public void damageOrderCritBossArmorExecute() {
        Game g = Kit.game(10);
        g.player.apply(new Mod(Stat.CRIT, .8f), new Mod(Stat.BOSS_DAMAGE, .5f), new Mod(Stat.EXECUTE, .3f));
        ((Kit.Fixed) g.random).value = 0;
        Entities.Enemy boss = g.spawnBoss(Data.Kind.WARLORD);
        boss.hp = boss.maxHp * .1f;
        float before = boss.hp;
        g.damageEnemy(boss, 10, false, true, false);
        assertEquals("Boss 吃加成但不被处决", before - 30, boss.hp, EPS);

        Entities.Enemy armored = dummy(g, 100, 100, 1000);
        armored.elite = Entities.Elite.ARMORED;
        g.damageEnemy(armored, 100, false, true, false);
        assertEquals(1000 - 200 * .78f, armored.hp, EPS);

        Entities.Enemy low = dummy(g, 100, 100, 100);
        low.hp = 29;
        float dealt = g.dealt;
        g.damageEnemy(low, 1, false, false, false);
        assertTrue(low.dead);
        assertEquals("处决伤害为当前生命+1", dealt + 30, g.dealt, EPS);
    }

    @Test
    public void lifestealOnlyOnWeaponHitsAndBurnNeverCrits() {
        Game g = Kit.game(1);
        g.player.apply(new Mod(Stat.LIFESTEAL, .5f));
        ((Kit.Fixed) g.random).value = 0;
        g.player.hp = 50;
        Entities.Enemy e = dummy(g, 100, 100, 1000);
        g.damageEnemy(e, 10, false, false, false);
        assertEquals(50, g.player.hp, EPS);
        assertEquals(990, e.hp, EPS);
        g.damageEnemy(e, 10, true, true, false);
        assertEquals(51, g.player.hp, EPS);
        assertEquals(970, e.hp, EPS);
    }

    @Test
    public void hitStopNeedsBigCritAndCooldown() {
        Game g = Kit.game(1);
        ((Kit.Fixed) g.random).value = 0;
        Entities.Enemy e = dummy(g, 100, 100, 1000);
        g.damageEnemy(e, 9, true, true, false);
        assertEquals(0, g.hitStop, 0);
        g.damageEnemy(e, 10, true, true, false);
        assertEquals(.03f, g.hitStop, EPS);
        g.hitStop = 0;
        g.damageEnemy(e, 10, true, true, false);
        assertEquals("90 毫秒内不重复", 0, g.hitStop, 0);
        g.settings.shake = false;
        g.clock = 1;
        g.damageEnemy(e, 10, true, true, false);
        assertEquals(0, g.hitStop, 0);
    }

    @Test
    public void hurtOrderDodgeShieldArmor() {
        Game g = Kit.game(1);
        Player p = g.player;
        p.apply(new Mod(Stat.DODGE, .5f), new Mod(Stat.SHIELD, 1));
        p.shield = 1;
        ((Kit.Fixed) g.random).value = .1f;
        g.hurt(20);
        assertEquals(.25f, p.invuln, EPS);
        assertEquals("闪避不耗盾", 1, p.shield);
        p.invuln = 0;
        ((Kit.Fixed) g.random).value = .9f;
        float hp = p.hp;
        g.hurt(20);
        assertEquals(0, p.shield);
        assertEquals(.45f, p.invuln, EPS);
        assertEquals(hp, p.hp, EPS);
        g.hurt(20);
        assertEquals("无敌期间免伤", hp, p.hp, EPS);
        p.invuln = 0;
        p.apply(new Mod(Stat.ARMOR, 10), new Mod(Stat.DAMAGE_TAKEN, .12f));
        g.hurt(20);
        assertEquals(hp - 20 * (100f / 170) * 1.12f, p.hp, EPS);
        assertEquals(.5f, p.invuln, EPS);
        assertEquals(hp - p.hp, g.taken, EPS);
    }

    @Test
    public void armorFormulaMinimumAndDeath() {
        assertEquals(1.12f, Rules.armorFactor(-2), EPS);
        Game g = Kit.game(1);
        g.player.apply(new Mod(Stat.ARMOR, 10000));
        float hp = g.player.hp;
        g.hurt(1);
        assertEquals(hp - 1, g.player.hp, EPS);
        g.player.invuln = 0;
        g.player.hp = .5f;
        g.hurt(100);
        assertEquals(Game.Phase.RESULT, g.phase);
        assertFalse(g.won);
    }

    @Test
    public void bomberSelfDestructGivesNothing() {
        Game g = Kit.game(6);
        Entities.Enemy e = g.create(Data.Kind.BOMBER, g.player.x + 60, g.player.y, Entities.Elite.NONE);
        g.enemies.add(e);
        float hp = g.player.hp;
        for (int i = 0; i < 60 && !e.dead; i++) {
            g.player.weapons.get(0).cooldown = 9;
            g.spawnTimer = 9;
            g.update(1f / 60, 0, 0);
        }
        assertTrue(e.dead);
        assertTrue(g.player.hp < hp);
        assertEquals(0, g.kills);
        assertTrue(g.drops.isEmpty());
    }

    @Test
    public void splitterMakesTwoWeakerSwarms() {
        Game g = Kit.game(5);
        g.enemies.clear();
        Entities.Enemy s = g.create(Data.Kind.SPLITTER, 300, 300, Entities.Elite.NONE);
        g.enemies.add(s);
        g.damageEnemy(s, 1e6f, false, false, false);
        g.spawnTimer = 9;
        g.update(1f / 60, 0, 0);
        assertEquals(2, g.enemies.size());
        float full = g.create(Data.Kind.SWARM, 0, 0, Entities.Elite.NONE).maxHp;
        for (Entities.Enemy e : g.enemies) {
            assertEquals(full * .7f, e.hp, EPS);
            assertEquals(full * .7f, e.maxHp, EPS);
        }
    }

    @Test
    public void bossIgnoresWaveScalingAndEnrages() {
        Game g = Kit.game(10);
        g.startWave(10);
        Entities.Enemy b = g.boss();
        assertEquals(1700 * 1.1f, b.hp, EPS);
        assertEquals(20 * .95f, b.damage, EPS);
        g.startWave(30);
        assertEquals(1700 * 1.1f * Math.pow(1.18, 10), g.boss().hp, 1);
        g.waveTime = .01f;
        g.spawnTimer = 9;
        g.player.invuln = 5;
        g.update(1f / 60, 0, 0);
        assertTrue(g.enraged);
        assertEquals(Game.Phase.PLAYING, g.phase);
        Entities.Enemy boss = g.boss();
        boss.hp = boss.maxHp * .49f;
        g.update(1f / 60, 0, 0);
        assertTrue(boss.phase2);
    }

    @Test
    public void edgeSpawnsStayAwayFromPlayer() {
        Game g = new Game(0, 1, new Settings(), new java.util.Random(3));
        for (int i = 0; i < 500; i++) {
            float[] at = g.edgePoint();
            assertTrue(Math.hypot(at[0] - g.player.x, at[1] - g.player.y) >= 300);
            assertTrue(at[0] <= 12 || at[0] >= Game.W - 12 || at[1] <= 12 || at[1] >= Game.H - 12);
        }
    }

    @Test
    public void dropCapMergesShardsAndPickupGivesXp() {
        Game g = Kit.game(1);
        for (int i = 0; i < Game.MAX_DROPS; i++) g.addDrop(Entities.DropType.SHARD, 20, 20, 1);
        g.addDrop(Entities.DropType.SHARD, 20, 20, 5);
        g.addDrop(Entities.DropType.HEAL, 20, 20, 20);
        assertEquals(Game.MAX_DROPS, g.drops.size());
        int total = 0;
        for (Entities.Drop d : g.drops) total += d.value;
        assertEquals(Game.MAX_DROPS + 5, total);
        g.collect(new Entities.Drop(Entities.DropType.SHARD, 0, 0, 10));
        assertEquals(10, g.player.coins);
        assertEquals(11, g.player.xp, EPS);
    }

    @Test
    public void weaponFormulas() {
        Game g = Kit.game(1);
        WeaponSlot w = new WeaponSlot(0, 2);
        g.player.apply(new Mod(Stat.DAMAGE, .5f), new Mod(Stat.ATTACK_SPEED, .25f));
        assertEquals(18 * 2.25f * 1.5f, w.damage(g.player), EPS);
        assertEquals(.68f * .87f / 1.25f, w.cooldownTime(g.player), EPS);
        g.player.apply(new Mod(Stat.ATTACK_SPEED, 100));
        assertEquals(.055f, w.cooldownTime(g.player), EPS);
        WeaponSlot blade = new WeaponSlot(10, 1);
        g.player.apply(new Mod(Stat.ORBIT, 1));
        assertEquals(4, blade.orbitCount(g.player));
    }

    @Test
    public void teslaChainsWithFalloff() {
        Game g = Kit.game(1);
        g.player.weapons.clear();
        g.player.weapons.add(new WeaponSlot(6, 0));
        Entities.Enemy a = dummy(g, g.player.x + 100, g.player.y, 1000);
        Entities.Enemy b = dummy(g, g.player.x + 200, g.player.y, 1000);
        Entities.Enemy c = dummy(g, g.player.x + 300, g.player.y, 1000);
        a.speed = b.speed = c.speed = 0;
        g.spawnTimer = 9;
        g.update(1f / 60, 0, 0);
        assertEquals(1000 - 21, a.hp, EPS);
        assertEquals(1000 - 21 * .78f, b.hp, EPS);
        assertEquals(1000 - 21 * .78f * .78f, c.hp, EPS);
    }

    @Test
    public void statCapsAndFloors() {
        Player p = new Player(Data.HEROES[0]);
        p.apply(new Mod(Stat.DODGE, 9), new Mod(Stat.CRIT, 9), new Mod(Stat.LIFESTEAL, 9),
                new Mod(Stat.EXECUTE, 9), new Mod(Stat.LUCK, 999), new Mod(Stat.ATTACK_SPEED, -9),
                new Mod(Stat.RANGE, -9), new Mod(Stat.SPEED, -9), new Mod(Stat.MAX_HP, -999));
        assertEquals(.6f, p.get(Stat.DODGE), EPS);
        assertEquals(.8f, p.get(Stat.CRIT), EPS);
        assertEquals(.5f, p.get(Stat.LIFESTEAL), EPS);
        assertEquals(.3f, p.get(Stat.EXECUTE), EPS);
        assertEquals(75, p.get(Stat.LUCK), EPS);
        assertEquals(-.5f, p.get(Stat.ATTACK_SPEED), EPS);
        assertEquals(-.5f, p.get(Stat.RANGE), EPS);
        assertEquals(-.5f, p.get(Stat.SPEED), EPS);
        assertEquals(20, p.maxHp(), EPS);
        assertEquals(20, p.hp, EPS);
        p.apply(new Mod(Stat.MAX_HP, 15));
        assertEquals(35, p.hp, EPS);
    }
}
