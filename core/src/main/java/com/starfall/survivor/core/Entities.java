package com.starfall.survivor.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class Entities {
    private Entities() {}

    public enum Elite { NONE, FRENZY, ARMORED }

    public enum Action { CHASE, WINDUP, DASH, FUSE }

    public static final class Enemy {
        public Data.Kind kind;
        public Elite elite = Elite.NONE;
        public boolean mini, dead, phase2;
        public float x, y, radius, hp, maxHp, speed, damage;
        public int xp;
        public float contactCd, actionTime, actionCd, shootCd, dirX, dirY, hitFlash;
        public float burnTime, burnTick, burnDps;
        public Action action = Action.CHASE;
        public final Map<Integer, Float> orbitCd = new HashMap<>();

        public boolean boss() {
            return kind.isBoss();
        }
    }

    public static final class Bullet {
        public float x, y, vx, vy, radius, damage, life, aoe, burn;
        public int pierce;
        public boolean homing;
        public int weapon;
        public final Set<Enemy> hit = new HashSet<>();
    }

    public static final class EnemyBullet {
        public float x, y, vx, vy, damage, life = 5;
    }

    public enum DropType { SHARD, HEAL, CHEST }

    public static final class Drop {
        public DropType type;
        public float x, y;
        public int value;

        public Drop(DropType type, float x, float y, int value) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.value = value;
        }
    }

    public enum FxType { ARC, RING, BEAM, BURST }

    public static final class Fx {
        public FxType type;
        public float x, y, x2, y2, radius, angle, arc, life, max;
        public int color;
    }
}
