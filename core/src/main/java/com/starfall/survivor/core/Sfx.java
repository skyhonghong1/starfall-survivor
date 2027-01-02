package com.starfall.survivor.core;

/** 声音事件：波形、起始频率、结束频率、时长、音量、最小触发间隔。 */
public enum Sfx {
    START(1, 220, 660, .35f, .35f, 0),
    WAVE(2, 330, 495, .25f, .3f, 0),
    BOSS_IN(3, 110, 55, .9f, .5f, 0),
    BOSS_DIE(4, 400, 40, 1.0f, .55f, 0),
    ENEMY_DIE(4, 240, 90, .07f, .12f, .05f),
    CHARGE(3, 120, 360, .5f, .16f, .15f),
    DASH(4, 900, 200, .2f, .2f, .1f),
    BOSS_SKILL(2, 180, 520, .35f, .35f, 0),
    BOMB(4, 160, 30, .45f, .45f, .08f),
    ROCKET(4, 220, 50, .25f, .3f, .08f),
    HURT(3, 200, 70, .22f, .45f, .05f),
    PICKUP(0, 880, 1320, .06f, .12f, .04f),
    HEAL(0, 520, 780, .22f, .25f, .05f),
    CHEST(1, 523, 1046, .35f, .3f, 0),
    BUY(1, 660, 990, .14f, .3f, 0),
    MERGE(1, 392, 1175, .4f, .35f, 0),
    RECYCLE(2, 500, 250, .18f, .25f, 0),
    LOCK(2, 300, 300, .07f, .25f, 0),
    UNLOCK(2, 450, 450, .07f, .25f, 0),
    REROLL(1, 350, 700, .12f, .22f, 0),
    PICK(1, 587, 880, .22f, .3f, 0),
    LEVELUP(1, 440, 1320, .45f, .3f, 0),
    PAUSE(0, 440, 220, .12f, .25f, 0),
    RESUME(0, 220, 440, .12f, .25f, 0),
    TOGGLE(2, 520, 640, .08f, .22f, 0),
    CLICK(0, 700, 700, .04f, .2f, 0),
    ERROR(3, 160, 120, .15f, .25f, .05f),
    TICK(2, 1000, 1000, .05f, .22f, .5f);

    public final int wave;
    public final float from, to, duration, volume, gap;

    Sfx(int wave, float from, float to, float duration, float volume, float gap) {
        this.wave = wave;
        this.from = from;
        this.to = to;
        this.duration = duration;
        this.volume = volume;
        this.gap = gap;
    }
}
