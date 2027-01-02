package com.starfall.survivor.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FlowTest {
    private static void step(Game g) {
        g.spawnTimer = 9;
        g.player.invuln = 5;
        g.update(1f / 60, 0, 0);
    }

    @Test
    public void bossWaveCannotBeSkippedUntilBossDies() {
        for (int wave : new int[] {10, 30}) {
            Game g = Kit.game(1);
            g.endless = wave > 20;
            g.startWave(wave);
            g.toggleSkipShop();
            assertEquals(wave, g.wave);
            assertEquals(Game.Phase.PLAYING, g.phase);
            assertTrue(g.skipShop);
            Kit.killBoss(g);
            assertEquals("记录过跳过：直接下一波", wave + 1, g.wave);
            assertEquals(Game.Phase.PLAYING, g.phase);
        }
    }

    @Test
    public void wave20VictoryBeatsSkipAndEndlessKeepsBuild() {
        Game g = Kit.game(20);
        g.startWave(20);
        g.toggleSkipShop();
        assertEquals(Game.Phase.PLAYING, g.phase);
        g.player.coins = 77;
        g.player.itemCount = 3;
        Kit.killBoss(g);
        assertEquals(Game.Phase.RESULT, g.phase);
        assertTrue(g.won);
        int kills = g.kills, level = g.player.level;
        assertTrue(g.continueEndless());
        assertEquals(21, g.wave);
        assertEquals(Game.Phase.PLAYING, g.phase);
        assertEquals(kills, g.kills);
        assertEquals(level, g.player.level);
        assertEquals(77, g.player.coins);
        assertEquals(3, g.player.itemCount);
        assertFalse(g.continueEndless());
    }

    @Test
    public void skippingNormalWaveStillPaysSupplyAndInterest() {
        for (int wave : new int[] {3, 5}) {
            Game g = Kit.game(1);
            g.startWave(wave);
            g.skipUpgrade = true;
            g.player.pending = 2;
            g.player.coins = 100;
            g.player.apply(new Mod(Stat.HARVEST, 10), new Mod(Stat.INTEREST, .1f));
            g.toggleSkipShop();
            assertEquals("点击不立即结束本波", wave, g.wave);
            finishWave(g);
            assertEquals(wave + 1, g.wave);
            assertEquals(121, g.player.coins);
            assertEquals(2, g.player.pending);
            assertTrue("开关保持开启", g.skipShop);
        }
    }

    @Test
    public void skippedShopOpensPendingUpgradeOnNextWave() {
        Game g = Kit.game(2);
        g.player.pending = 1;
        g.skipUpgrade = true;
        g.toggleSkipShop();
        finishWave(g);
        assertEquals(3, g.wave);
        g.toggleSkipUpgrade();
        assertEquals(Game.Phase.UPGRADE, g.phase);
        g.choose(0);
        assertEquals(Game.Phase.PLAYING, g.phase);
    }

    @Test
    public void skipUpgradeToggle() {
        Game g = Kit.game(1);
        g.toggleSkipUpgrade();
        g.player.pending = 2;
        step(g);
        assertEquals(Game.Phase.PLAYING, g.phase);
        assertEquals(2, g.player.pending);
        g.toggleSkipUpgrade();
        assertEquals(Game.Phase.UPGRADE, g.phase);
        assertEquals(3, g.choices.size());
    }

    @Test
    public void upgradeChainAppliesImmediatelyAndReturnsToSource() {
        Game g = Kit.game(1);
        g.player.pending = 2;
        step(g);
        assertEquals(Game.Phase.UPGRADE, g.phase);
        float time = g.time;
        g.update(1, 1, 1);
        assertEquals("升级时战斗停止", time, g.time, 0);
        Data.Item first = Data.UPGRADES[g.choices.get(0)];
        float before = g.player.get(first.mods[0].stat);
        g.choose(0);
        assertTrue(g.player.get(first.mods[0].stat) > before);
        assertEquals(1, g.player.pending);
        assertEquals(Game.Phase.UPGRADE, g.phase);
        g.choose(1);
        assertEquals(Game.Phase.PLAYING, g.phase);
    }

    @Test
    public void waveEndUpgradeThenShop() {
        Game g = Kit.game(1);
        g.player.pending = 1;
        g.waveTime = .001f;
        step(g);
        assertEquals(Game.Phase.UPGRADE, g.phase);
        g.choose(0);
        assertEquals(Game.Phase.SHOP, g.phase);
        g.nextWave();
        assertEquals(2, g.wave);
    }

    @Test
    public void wave20PendingUpgradesResolveBeforeVictory() {
        Game g = Kit.game(20);
        g.startWave(20);
        g.player.pending = 1;
        g.endWave();
        assertEquals(Game.Phase.UPGRADE, g.phase);
        g.choose(0);
        assertEquals(Game.Phase.RESULT, g.phase);
        assertTrue(g.won);

        Game h = Kit.game(20);
        h.skipUpgrade = true;
        h.player.pending = 3;
        h.endWave();
        assertEquals(Game.Phase.RESULT, h.phase);
    }

    @Test
    public void waveStartResetsBattleButKeepsDrops() {
        Game g = Kit.game(1);
        g.player.apply(new Mod(Stat.SHIELD, 2));
        g.player.hp = 3;
        g.player.x = 10;
        g.addDrop(Entities.DropType.SHARD, 20, 20, 4);
        Kit.dummy(g, 100, 100, 10);
        g.startWave(2);
        assertEquals(g.player.maxHp(), g.player.hp, 0);
        assertEquals(2, g.player.shield);
        assertEquals(Game.W / 2, g.player.x, 0);
        assertEquals(1, g.player.invuln, 0);
        assertEquals(1, g.drops.size());
        assertTrue(g.enemies.isEmpty());
    }

    @Test
    public void appBackNavigationAndAutoPause() {
        App app = new App(new java.util.Random(1));
        assertFalse(app.back());
        app.showSelect();
        assertTrue(app.back());
        assertEquals(App.Screen.MENU, app.screen);
        app.startRun();
        app.back();
        assertEquals(Game.Phase.PAUSED, app.game.phase);
        app.back();
        assertEquals(Game.Phase.PLAYING, app.game.phase);
        app.open(App.Overlay.SETTINGS);
        assertEquals("战斗中打开设置先暂停", Game.Phase.PAUSED, app.game.phase);
        app.open(App.Overlay.CONFIRM_QUIT);
        app.back();
        assertEquals(App.Overlay.SETTINGS, app.top());
        app.back();
        assertNull(app.top());
        app.game.resume();
        app.autoPause();
        assertEquals(Game.Phase.PAUSED, app.game.phase);
        app.openStickSetup();
        app.moveStickDraft(.3f, .6f);
        app.closeStickSetup(true);
        assertTrue(app.settings.fixedStick);
        assertEquals(.3f, app.settings.stickX, .001f);
        app.toMenu();
        assertNull(app.game);
    }

    @Test
    public void inputGuardOnlyForPopupsDuringBattle() {
        App app = new App(new java.util.Random(1));
        app.startRun();
        app.tick(.016f);
        app.game.player.pending = 1;
        app.game.update(.016f, 0, 0);
        app.tick(.016f);
        assertTrue(app.inputBlocked());
        app.tick(.5f);
        assertFalse(app.inputBlocked());
    }

    @Test
    public void resultUpdatesRecordOnceAndKeepsCleared() {
        App app = new App(new java.util.Random(1));
        app.startRun();
        app.game.startWave(20);
        app.game.skipUpgrade = true;
        app.game.endWave();
        app.tick(.016f);
        assertTrue(app.newRecord);
        assertTrue(app.record.cleared);
        app.continueEndless();
        app.game.startWave(25);
        app.game.player.invuln = 0;
        app.game.player.shield = 0;
        app.game.hurt(1e6f);
        app.tick(.016f);
        assertEquals(25, app.record.wave);
        assertTrue(app.record.cleared);
        Record r = new Record();
        r.load(app.record.save());
        assertEquals(app.record.summary(), r.summary());
        assertFalse(r.submit(3, 999, 1, false));
        assertEquals("最佳：尚未出战", new Record().summary());
    }

    @Test
    public void settingsRoundTrip() {
        Settings s = new Settings();
        s.fx = Settings.Fx.LOW;
        s.fixedStick = true;
        s.stickX = .2f;
        s.musicVolume = .9f;
        Settings t = new Settings();
        t.load(s.save());
        assertEquals(Settings.Fx.LOW, t.fx);
        assertTrue(t.fixedStick);
        assertEquals(.2f, t.stickX, 0);
        assertEquals(.9f, t.musicVolume, 0);
        assertEquals(.45f, new Settings().sfxVolume, 0);
        assertFalse(t.hitStopAllowed());
    }

    private static void finishWave(Game g) {
        g.enemies.clear();
        g.waveTime = .001f;
        g.player.invuln = 5;
        g.spawnTimer = 9;
        g.update(1f / 60, 0, 0);
    }

    @Test
    public void skipShopToggleCanBeTurnedOff() {
        Game g = Kit.game(1);
        g.toggleSkipShop();
        g.toggleSkipShop();
        finishWave(g);
        assertEquals(1, g.wave);
        assertEquals(Game.Phase.SHOP, g.phase);
    }

    @Test
    public void speedCyclesOneTwoThree() {
        Game g = Kit.game(1);
        assertEquals(1, g.speed);
        g.cycleSpeed();
        assertEquals(2, g.speed);
        g.cycleSpeed();
        assertEquals(3, g.speed);
        g.cycleSpeed();
        assertEquals(1, g.speed);
    }
}
