package com.starfall.survivor.core;

import java.util.Random;

/** 测试夹具：固定随机数。 */
final class Kit {
    private Kit() {}

    /** nextFloat 恒为给定值，nextInt 恒为 0。 */
    static final class Fixed extends Random {
        float value;

        Fixed(float value) {
            this.value = value;
        }

        @Override
        public float nextFloat() {
            return value;
        }

        @Override
        public int nextInt(int bound) {
            return 0;
        }

        @Override
        public boolean nextBoolean() {
            return false;
        }
    }

    static Game game(int wave) {
        Game g = new Game(0, 1, new Settings(), new Fixed(.99f));
        if (wave != 1) g.startWave(wave);
        g.enemies.clear();
        g.drops.clear();
        g.player.invuln = 0;
        return g;
    }

    static Entities.Enemy dummy(Game g, float x, float y, float hp) {
        Entities.Enemy e = g.create(Data.Kind.CHASER, x, y, Entities.Elite.NONE);
        e.hp = e.maxHp = hp;
        g.enemies.add(e);
        return e;
    }

    static void killBoss(Game g) {
        g.damageEnemy(g.boss(), 1e9f, false, false, false);
        for (int i = 0; i < 5; i++) {
            g.player.invuln = 5;
            g.spawnTimer = 9;
            g.update(1f / 60, 0, 0);
        }
    }
}
