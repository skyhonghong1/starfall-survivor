package com.starfall.survivor;

import com.starfall.survivor.core.App;
import com.starfall.survivor.core.ArenaLayout;
import com.starfall.survivor.core.Data;
import com.starfall.survivor.core.Entities;
import com.starfall.survivor.core.Feed;
import com.starfall.survivor.core.Game;
import com.starfall.survivor.core.Player;
import com.starfall.survivor.core.Settings;
import com.starfall.survivor.core.Stick;
import com.starfall.survivor.core.WeaponSlot;

/** 战斗场地与两翼 HUD。 */
final class Battle {
    private Battle() {}

    static void draw(Ui u, boolean interactive) {
        Painter p = u.p;
        Game g = u.app.game;
        p.rect(0, 0, u.width, u.height, Theme.VOID);
        ArenaLayout a = new ArenaLayout(u.width, u.height);
        float sx = 0, sy = 0;
        if (g.shake > 0 && u.app.settings.shake && !u.app.settings.reducedMotion) {
            sx = (float) Math.sin(u.clock * 90) * g.shake * 18;
            sy = (float) Math.cos(u.clock * 70) * g.shake * 12;
        }
        p.canvas.save();
        p.canvas.translate(a.x + sx, a.y + sy);
        p.canvas.scale(a.scale, a.scale);
        p.canvas.clipRect(0, 0, Game.W, Game.H);
        world(u, g, a.scale);
        p.canvas.restore();
        p.frame(a.x, a.y, Game.W * a.scale, Game.H * a.scale, 1, Theme.LINE);
        vignette(u, g);
        hud(u, g, a, interactive);
    }

    private static void world(Ui u, Game g, float scale) {
        Painter p = u.p;
        Settings.Fx fx = u.app.settings.fx;
        boolean motion = !u.app.settings.reducedMotion;
        float pulse = motion && fx != Settings.Fx.LOW
                ? .5f + .5f * (float) Math.sin(u.clock * (fx == Settings.Fx.HIGH ? 5 : 2.5f)) : .5f;
        p.rect(0, 0, Game.W, Game.H, Theme.FIELD);
        for (int x = 100; x < Game.W; x += 100) p.rect(x, 0, 2, Game.H, 0x0BFFFFFF);
        for (int y = 100; y < Game.H; y += 100) p.rect(0, y, Game.W, 2, 0x0BFFFFFF);

        for (Entities.Drop d : g.drops) {
            if (d.type == Entities.DropType.SHARD) {
                p.diamond(d.x, d.y, 8, Theme.DUST);
            } else if (d.type == Entities.DropType.HEAL) {
                p.rect(d.x - 10, d.y - 3.5f, 20, 7, Theme.OK);
                p.rect(d.x - 3.5f, d.y - 10, 7, 20, Theme.OK);
            } else {
                p.facet(d.x - 15, d.y - 12, 30, 24, 6, Theme.DUST);
                p.rect(d.x - 15, d.y - 3, 30, 4, Theme.ON_DUST);
            }
        }
        for (Entities.Enemy e : g.enemies) enemy(u, g, e, pulse);

        Player pl = g.player;
        int tint = pl.hero.tint;
        if (fx != Settings.Fx.LOW) p.circle(pl.x, pl.y, 40 + pulse * 5, Theme.alpha(tint, .18f));
        p.ring(pl.x, pl.y, 34, 4, Theme.alpha(tint, .85f));
        boolean blink = pl.invuln > 0 && (int) (u.clock * 20) % 2 == 0;
        p.sprite(u.sprites.get("player", tint), pl.x, pl.y - 3, 43, blink ? .45f : 1);
        for (int i = 0; i < pl.shield; i++) p.ring(pl.x, pl.y, 42 + i * 7, 3, Theme.alpha(Theme.SIGNAL, .8f));

        for (WeaponSlot w : pl.weapons) {
            if (w.def().type != Data.WeaponType.ORBIT) continue;
            int n = w.orbitCount(pl);
            float range = w.range(pl);
            for (int i = 0; i < n; i++) {
                double a = w.angle + i * Math.PI * 2 / n;
                Icons.weapon(p, w.weapon, pl.x + (float) Math.cos(a) * range, pl.y + (float) Math.sin(a) * range,
                        28, Theme.SIGNAL);
            }
        }
        for (Entities.Bullet b : g.bullets) {
            int color = b.burn > 0 ? 0xFFFF8A3D : b.aoe > 0 ? Theme.DUST : b.homing ? 0xFFC08BFF : Theme.SIGNAL;
            if (b.burn > 0 || b.aoe > 0 || b.homing) {
                p.circle(b.x, b.y, b.radius + 2, color);
            } else {
                float len = (float) Math.hypot(b.vx, b.vy);
                p.line(b.x, b.y, b.x - b.vx / len * 18, b.y - b.vy / len * 18, b.radius + 1, color);
            }
        }
        for (Entities.Fx f : g.fx) effect(p, f, fx);
        for (Entities.EnemyBullet b : g.enemyBullets) {
            p.circle(b.x, b.y, 11, 0xFF2A0712);
            p.circle(b.x, b.y, 8, Theme.HIT);
            p.circle(b.x, b.y, 3.5f, 0xFFFFD0D4);
        }
        for (Feed.Text t : g.feed.texts) {
            int color = t.tone == Feed.Tone.CRIT ? Theme.DUST : t.tone == Feed.Tone.HEAL ? Theme.OK
                    : t.tone == Feed.Tone.DODGE ? Theme.SIGNAL : t.tone == Feed.Tone.HURT ? Theme.HIT : Theme.INK;
            float size = (t.tone == Feed.Tone.CRIT || t.tone == Feed.Tone.HURT ? 16 : 12) / scale;
            float alpha = Math.min(1, (.8f - t.age) * 3);
            p.text(t.display(), t.x, t.y, size, Theme.alpha(color, alpha), Painter.CENTER, true);
        }
    }

    private static int tint(Data.Kind k) {
        switch (k) {
            case SHOOTER: return 0xFFC1B3D2;
            case SPLITTER: return 0xFFB7D68A;
            case CHARGER: return 0xFFFF8A70;
            case BOMBER: return 0xFFFFD166;
            case SUPPORT: return 0xFF7EE0A0;
            case SNIPER: return 0xFF7FA8FF;
            case ORBITER: return 0xFF63E6E2;
            case WARLORD: return 0xFFFF9AA6;
            case MOTHER: return 0xFFC08BFF;
            default: return 0xFFDFB39E;
        }
    }

    private static String spriteName(Data.Kind k) {
        switch (k) {
            case CHASER:
            case SPLITTER: return "chaser";
            case SWARM: return "swarm";
            case TANK: return "tank";
            case CHARGER:
            case BOMBER: return "special";
            case WARLORD: return "boss1";
            case MOTHER: return "boss2";
            default: return "shooter";
        }
    }

    private static void enemy(Ui u, Game g, Entities.Enemy e, float pulse) {
        Painter p = u.p;
        float size = e.boss() ? e.radius * 4.35f : e.mini ? e.radius * 4.6f
                : e.kind == Data.Kind.SWARM ? e.radius * 2.47f : e.kind == Data.Kind.TANK ? e.radius * 2.6f : e.radius * 2.73f;
        if (e.action == Entities.Action.FUSE) p.circle(e.x, e.y, 110, Theme.alpha(Theme.HIT, .18f + .15f * pulse));
        if (e.action == Entities.Action.WINDUP) {
            float reach = e.boss() ? 360 : 240;
            p.line(e.x, e.y, e.x + e.dirX * reach, e.y + e.dirY * reach, e.radius, Theme.alpha(Theme.HIT, .3f));
        }
        if (e.mini) p.ring(e.x, e.y, e.radius + 12, 5, Theme.DUST);
        if (e.elite == Entities.Elite.FRENZY) p.ring(e.x, e.y, e.radius + 7, 3, Theme.HIT);
        if (e.elite == Entities.Elite.ARMORED) {
            float r = e.radius + 7;
            p.frame(e.x - r, e.y - r, r * 2, r * 2, 3, 0xFFC2D4E0);
        }
        p.sprite(u.sprites.get(spriteName(e.kind), tint(e.kind)), e.x, e.y, size, 1);
        if (e.hitFlash > 0) p.circle(e.x, e.y, e.radius * .8f, 0x66FFFFFF);
        if (e.burnTime > 0) p.diamond(e.x, e.y - e.radius - 10, 7, 0xFFFF8A3D);
        if (!e.boss() && (e.mini || e.elite != Entities.Elite.NONE)) {
            float w = e.radius * 2;
            p.rect(e.x - e.radius, e.y + e.radius + 8, w, 6, Theme.TRACK);
            p.rect(e.x - e.radius, e.y + e.radius + 8, w * Math.max(0, e.hp / e.maxHp), 6, Theme.HIT);
        }
    }

    private static void effect(Painter p, Entities.Fx f, Settings.Fx quality) {
        float t = f.life / f.max;
        if (f.type == Entities.FxType.ARC) {
            p.arc(f.x, f.y, f.radius, (float) Math.toDegrees(f.angle - f.arc / 2), (float) Math.toDegrees(f.arc),
                    Theme.alpha(f.color, .35f * t));
        } else if (f.type == Entities.FxType.RING) {
            p.ring(f.x, f.y, f.radius * (1 - t * .6f), 6, Theme.alpha(f.color, t));
        } else if (f.type == Entities.FxType.BEAM) {
            float mx = (f.x + f.x2) / 2 + (f.y2 - f.y) * .08f, my = (f.y + f.y2) / 2 - (f.x2 - f.x) * .08f;
            p.poly(new float[] {f.x, f.y, mx, my, f.x2, f.y2}, Theme.alpha(f.color, t), 5, false, false);
        } else if (quality != Settings.Fx.LOW) {
            for (int i = 0; i < 7; i++) {
                double a = i * .9 + f.x;
                float d = f.radius * (1 + (1 - t) * 2);
                p.diamond(f.x + (float) Math.cos(a) * d, f.y + (float) Math.sin(a) * d, 7 * t, Theme.alpha(f.color, t));
            }
        }
    }

    private static void vignette(Ui u, Game g) {
        Player pl = g.player;
        boolean low = pl.hp < pl.maxHp() * .35f;
        if (!low && g.hurtFlash <= 0) return;
        boolean calm = u.app.settings.fx == Settings.Fx.LOW || u.app.settings.reducedMotion;
        float a = g.hurtFlash > 0 ? .55f : calm ? .4f : .25f + .2f * (float) Math.sin(u.clock * 4);
        for (int i = 0; i < 4; i++) {
            int c = Theme.alpha(Theme.HIT, a * (1 - i * .25f));
            float t = 5, d = i * t;
            u.p.rect(d, d, u.width - d * 2, t, c);
            u.p.rect(d, u.height - d - t, u.width - d * 2, t, c);
            u.p.rect(d, d + t, t, u.height - d * 2 - t * 2, c);
            u.p.rect(u.width - d - t, d + t, t, u.height - d * 2 - t * 2, c);
        }
    }

    private static void hud(Ui u, Game g, ArenaLayout a, boolean interactive) {
        Painter p = u.p;
        App app = u.app;
        Player pl = g.player;
        float wing = a.overlay ? ArenaLayout.MIN_WING : a.x;
        float lx = (wing - 60) / 2;
        p.facet(lx, 8, 60, 30, 7, Theme.SIGNAL);
        p.text("Lv " + pl.level, lx + 30, 23, 16, Theme.ON_SIGNAL, Painter.CENTER, true);
        float h = 120, hp = Math.max(0, pl.hp / pl.maxHp()), xp = Math.max(0, Math.min(1, pl.xp / pl.nextXp));
        p.rect(lx + 12, 46, 20, h, Theme.TRACK);
        p.rect(lx + 12, 46 + h * (1 - hp), 20, h * hp, Theme.HIT);
        p.rect(lx + 40, 46, 8, h, Theme.TRACK);
        p.rect(lx + 40, 46 + h * (1 - xp), 8, h * xp, Theme.SIGNAL);
        p.fit(Math.round((float) Math.ceil(pl.hp)) + "/" + Math.round(pl.maxHp()), lx + 30, 180, 64, 12,
                Theme.INK, Painter.CENTER, true);
        for (int i = 0; i < Math.min(pl.shield, 6); i++) p.diamond(lx + 8 + i * 9, 198, 4, Theme.SIGNAL);

        float rx = u.width - wing;
        float cx = rx + wing / 2;
        p.facet(cx - 26, 8, 52, 48, 9, Theme.HULL);
        Icons.pause(p, cx, 32, Theme.INK);
        p.text("第 " + g.wave + " 波" + (g.endless ? " ∞" : ""), cx, 70, 11, Theme.DIM, Painter.CENTER, false);
        int left = (int) Math.ceil(g.waveTime);
        boolean urgent = g.enraged || left <= 5;
        float beat = left <= 5 && !g.enraged && !app.settings.reducedMotion ? 1 + (g.waveTime % 1) * .15f : 1;
        p.text(g.enraged ? "狂暴" : Integer.toString(left), cx, 96, (g.enraged ? 20 : 28) * beat,
                urgent ? Theme.HIT : Theme.INK, Painter.CENTER, true);
        String coins = Integer.toString(pl.coins);
        p.diamond(cx - p.width(coins, 15, true) / 2 - 8, 122, 5, Theme.DUST);
        p.text(coins, cx + 4, 122, 15, Theme.DUST, Painter.CENTER, true);
        int slot = 0;
        for (int index : pl.displayOrder()) {
            WeaponSlot w = pl.weapons.get(index);
            float x = cx - 36 + (slot % 2) * 38, y = 136 + (slot / 2) * 38;
            u.weaponSlot(x, y, 34, w.weapon, w.tier, null, null);
            if (w.def().type != Data.WeaponType.ORBIT && w.cooldown > 0) {
                float k = Math.min(1, w.cooldown / w.cooldownTime(pl));
                p.rect(x, y, 34, 34 * k, 0x88000000);
            }
            slot++;
        }
        for (; slot < 6; slot++) u.weaponSlot(cx - 36 + (slot % 2) * 38, 136 + (slot / 2) * 38, 34, -1, 0, null, null);

        float bx = cx - 33, uy = u.height - 110, sy = u.height - 56;
        toggle(p, bx, uy, cx, "跳过升级" + (pl.pending > 0 ? "(" + pl.pending + ")" : ""), g.skipUpgrade);
        toggle(p, bx, sy, cx, "跳过商店", g.skipShop);
        p.facet(lx, 210, 60, 44, 7, g.speed > 1 ? Theme.DUST : Theme.HULL);
        int speedInk = g.speed > 1 ? Theme.ON_DUST : Theme.INK;
        p.text(g.speed + "×", lx + 30, 225, 17, speedInk, Painter.CENTER, true);
        p.text("倍速", lx + 30, 243, 10, speedInk, Painter.CENTER, false);

        Entities.Enemy boss = g.boss();
        if (boss != null) {
            float w = 400, x = (u.width - w) / 2;
            p.text(boss.kind.label, x, 14, 12, Theme.INK, Painter.LEFT, true);
            if (boss.phase2) p.text("二阶段", x + w, 14, 12, Theme.HIT, Painter.RIGHT, true);
            p.rect(x, 24, w, 10, Theme.TRACK);
            p.rect(x, 24, w * Math.max(0, boss.hp / boss.maxHp), 10, Theme.HIT);
            p.rect(x + w / 2 - 1, 24, 2, 10, Theme.INK);
        }
        if (!interactive) return;
        u.area("pause", cx - 26, 8, 52, 48, g::pause);
        u.area("skipUpgrade", bx, uy, 66, 48, g::toggleSkipUpgrade);
        u.area("skipShop", bx, sy, 66, 48, g::toggleSkipShop);
        u.area("speed", lx, 210, 60, 44, g::cycleSpeed);
        stick(u);
    }

    private static void toggle(Painter p, float x, float y, float cx, String label, boolean on) {
        p.facet(x, y, 66, 48, 7, on ? Theme.DUST : Theme.HULL);
        int ink = on ? Theme.ON_DUST : Theme.INK;
        p.fit(label, cx, y + 17, 62, 11, ink, Painter.CENTER, true);
        p.text(on ? "已开启" : "关", cx, y + 34, 10, ink, Painter.CENTER, false);
    }

    private static void stick(Ui u) {
        Painter p = u.p;
        Stick s = u.stick;
        float cx, cy;
        if (s.active) {
            cx = s.cx;
            cy = s.cy;
        } else if (u.app.settings.fixedStick) {
            cx = u.app.settings.stickRatioX() * u.width;
            cy = u.app.settings.stickRatioY() * u.height;
        } else {
            return;
        }
        p.circle(cx, cy, Stick.RADIUS, 0x14FFFFFF);
        p.ring(cx, cy, Stick.RADIUS, 2, 0x44FFFFFF);
        p.circle(cx + s.kx, cy + s.ky, 22, 0x66FFFFFF);
    }

    /** 提示条与“已获得”横幅，画在所有界面之上。 */
    static void toasts(Ui u) {
        Painter p = u.p;
        Feed feed = u.app.game.feed;
        Game.Phase phase = u.app.game.phase;
        if (phase == Game.Phase.RESULT) return;
        boolean battle = phase == Game.Phase.PLAYING;
        // 战斗中波次横幅在上、其余在下；补给站底部是按钮，提示改放顶部空白处
        boolean shop = phase == Game.Phase.SHOP && u.app.top() == null;
        float bottom = u.height - (battle ? 22 : 14);
        float top = shop ? 28 : u.app.game.boss() != null ? 50 : 22;
        for (int i = feed.toasts.size() - 1; i >= 0; i--) {
            Feed.Toast t = feed.toasts.get(i);
            boolean banner = t.text.startsWith("第 ") || t.text.startsWith("Boss") || t.text.startsWith("小 Boss");
            if (banner && !battle) continue;
            float w = p.width(t.text, 12, false) + 28;
            boolean atTop = banner || shop;
            float y = atTop ? top : bottom;
            if (atTop) top += 28;
            else bottom -= 28;
            p.facet((u.width - w) / 2, y - 12, w, 24, 6, t.error ? Theme.DANGER : Theme.RAISED);
            p.text(t.text, u.width / 2, y, 12, t.error ? Theme.ON_DANGER : Theme.INK, Painter.CENTER, false);
        }
        if (feed.acquired != null && u.app.top() == null) {
            String s = "已获得：" + feed.acquired;
            float w = p.width(s, 13, true) + 32;
            float y = battle ? u.height * .24f : 6;
            p.facet((u.width - w) / 2, y, w, 30, 7, Theme.DUST);
            p.text(s, u.width / 2, y + 15, 13, Theme.ON_DUST, Painter.CENTER, true);
            u.area("acquired", (u.width - w) / 2, y, w, 30, () -> feed.acquired = null);
        }
    }
}
