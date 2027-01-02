package com.starfall.survivor;

import com.starfall.survivor.core.App;
import com.starfall.survivor.core.Data;
import com.starfall.survivor.core.Fmt;
import com.starfall.survivor.core.Player;
import com.starfall.survivor.core.Rules;
import com.starfall.survivor.core.Settings;
import com.starfall.survivor.core.Shop;
import com.starfall.survivor.core.StatPanel;
import com.starfall.survivor.core.WeaponSlot;

/** 设置、属性、武器操作与确认弹窗。 */
final class Overlays {
    private Overlays() {}

    static void statGroup(Ui u, Player player, int group, float x, float y, float width, float step) {
        for (StatPanel.Row r : StatPanel.rows(player)) {
            if (r.group != group) continue;
            int color = r.grade == StatPanel.Grade.POSITIVE ? Theme.OK
                    : r.grade == StatPanel.Grade.NEGATIVE ? Theme.HIT
                    : r.grade == StatPanel.Grade.CAPPED ? Theme.DUST : Theme.INK;
            u.p.text(r.label, x, y, 12, Theme.DIM, Painter.LEFT, false);
            u.p.fit(r.value, x + width, y, width - u.p.width(r.label, 12, false) - 6, 12, color, Painter.RIGHT, true);
            y += step;
        }
    }

    static void statColumns(Ui u, Player player, float x, float y, float width) {
        float column = (width - 32) / 3;
        for (int g = 0; g < 3; g++) {
            float cx = x + g * (column + 16);
            u.p.text(StatPanel.GROUPS[g], cx, y, 13, Theme.SIGNAL, Painter.LEFT, true);
            statGroup(u, player, g, cx, y + 22, column, 19);
        }
    }

    static void draw(Ui u, App.Overlay overlay) {
        switch (overlay) {
            case SETTINGS:
                settings(u);
                break;
            case STATS:
                stats(u);
                break;
            case WEAPON:
                weapon(u);
                break;
            default:
                confirm(u, overlay);
        }
    }

    private static void sheet(Ui u, float w, float h) {
        u.p.facet((u.width - w) / 2, (u.height - h) / 2, w, h, 10, Theme.HULL);
    }

    private static void stats(Ui u) {
        App app = u.app;
        sheet(u, 620, 350);
        float x = (u.width - 620) / 2, y = (u.height - 350) / 2;
        u.p.text("当前属性", x + 22, y + 32, 20, Theme.INK, Painter.LEFT, true);
        u.button("close", x + 534, y + 14, 64, 36, "关闭", Ui.PLAIN, 13, app::closeOverlay);
        statColumns(u, app.game.player, x + 22, y + 76, 576);
    }

    private static void slider(Ui u, String id, String label, float x, float y, float value, boolean muted,
                               java.util.function.Consumer<Float> set, Runnable mute) {
        Painter p = u.p;
        p.text(label, x, y + 22, 13, Theme.INK, Painter.LEFT, false);
        float sx = x + 52, sw = 140;
        p.rect(sx, y + 19, sw, 6, Theme.TRACK);
        p.rect(sx, y + 19, sw * value, 6, muted ? Theme.LINE : Theme.DUST);
        p.circle(sx + sw * value, y + 22, 9, muted ? Theme.DIM : Theme.DUST);
        u.drag(id, sx - 8, y, sw + 16, 44, (px, py) -> {
            set.accept(Math.max(0, Math.min(1, (px - sx) / sw)));
            u.app.settingsDirty = true;
        });
        u.button(id + "mute", x + 212, y + 4, 62, 36, muted ? "静音" : "有声", Ui.PLAIN, 13, mute);
    }

    private static void toggle(Ui u, String id, String label, float x, float y, boolean on, Runnable flip) {
        u.p.text(label, x, y + 22, 13, Theme.INK, Painter.LEFT, false);
        u.button(id, x + 212, y + 4, 62, 36, on ? "开" : "关", on ? Ui.ON : Ui.PLAIN, 13, flip);
    }

    private static void settings(Ui u) {
        App app = u.app;
        Settings s = app.settings;
        sheet(u, 640, 356);
        float x = (u.width - 640) / 2 + 24, y = (u.height - 356) / 2 + 16;
        u.p.text("设置", x, y + 18, 20, Theme.INK, Painter.LEFT, true);
        u.button("done", x + 528, y, 64, 36, "完成", Ui.GO, 13, app::closeOverlay);
        slider(u, "sfx", "音效", x, y + 52, s.sfxVolume, s.sfxMuted, v -> s.sfxVolume = v, () -> {
            s.sfxMuted = !s.sfxMuted;
            app.settingsDirty = true;
        });
        slider(u, "music", "音乐", x, y + 102, s.musicVolume, s.musicMuted, v -> s.musicVolume = v, () -> {
            s.musicMuted = !s.musicMuted;
            app.settingsDirty = true;
        });
        u.p.text("特效", x, y + 174, 13, Theme.INK, Painter.LEFT, false);
        String[] names = {"高", "中", "低"};
        for (int i = 0; i < 3; i++) {
            final Settings.Fx fx = Settings.Fx.values()[i];
            u.button("fx" + i, x + 52 + i * 58, y + 156, 52, 36, names[i], s.fx == fx ? Ui.SELECTED : Ui.PLAIN, 13, () -> {
                s.fx = fx;
                app.settingsDirty = true;
            });
        }
        toggle(u, "shake", "命中震屏", x, y + 202, s.shake, () -> {
            s.shake = !s.shake;
            app.settingsDirty = true;
        });
        toggle(u, "vibrate", "设备震动", x, y + 252, s.vibrate, () -> {
            s.vibrate = !s.vibrate;
            app.settingsDirty = true;
        });
        float rx = x + 318;
        u.p.text("摇杆", rx, y + 74, 13, Theme.INK, Painter.LEFT, false);
        u.button("follow", rx + 44, y + 56, 110, 36, "跟随手指", s.fixedStick ? Ui.PLAIN : Ui.SELECTED, 13, () -> {
            s.fixedStick = false;
            app.settingsDirty = true;
        });
        u.button("fixed", rx + 162, y + 56, 110, 36, "固定位置", s.fixedStick ? Ui.SELECTED : Ui.PLAIN, 13, () -> {
            s.fixedStick = true;
            app.settingsDirty = true;
        });
        u.button("place", rx + 44, y + 108, 228, 40, "重新放置摇杆", Ui.PLAIN, 13, app::openStickSetup);
        if (app.game != null && app.screen == App.Screen.RUN) {
            u.button("quit", rx, y + 272, 274, 44, "退出本局", Ui.BAD, 14, () -> app.open(App.Overlay.CONFIRM_QUIT));
        }
    }

    private static void weapon(Ui u) {
        App app = u.app;
        Player player = app.game.player;
        if (app.weaponIndex < 0 || app.weaponIndex >= player.weapons.size()) return;
        int index = app.weaponIndex;
        WeaponSlot w = player.weapons.get(index);
        sheet(u, 400, 250);
        float x = (u.width - 400) / 2 + 20, y = (u.height - 250) / 2 + 20;
        u.weaponSlot(x, y, 56, w.weapon, w.tier, null, null);
        u.p.text(w.title(), x + 70, y + 16, 20, Theme.INK, Painter.LEFT, true);
        u.p.fit("伤害 " + Fmt.number(w.damage(player)) + "　冷却 " + Fmt.number(w.cooldownTime(player)) + " 秒　射程 "
                + Math.round(w.range(player)), x + 70, y + 44, 290, 12, Theme.DIM, Painter.LEFT, false);
        boolean merge = Shop.canMerge(player, index);
        String hint = merge ? "另有一把同名同阶，可合成为 " + Fmt.tier(w.tier + 1) + " 阶。"
                : w.tier == 3 ? "已是最高阶。" : "没有第二把同名同阶，暂时不能合成。";
        u.p.text(hint, x, y + 82, 12, Theme.DIM, Painter.LEFT, false);
        if (merge) {
            u.button("merge", x, y + 104, 176, 48, "合成为 " + Fmt.tier(w.tier + 1) + " 阶", Ui.GO, 15,
                    () -> app.open(App.Overlay.CONFIRM_MERGE));
        } else {
            u.button("merge", x, y + 104, 176, 48, "不能合成", Ui.PLAIN, 15, null);
        }
        u.button("sell", x + 184, y + 104, 176, 48, "转转回收 +" + Rules.recyclePrice(w.weapon, w.tier), Ui.PLAIN, 15, () -> {
            if (player.weapons.size() <= 1) app.game.feed.toast("至少保留一把武器", true);
            else app.open(App.Overlay.CONFIRM_RECYCLE);
        });
        u.button("close", x, y + 162, 360, 44, "关闭", Ui.PLAIN, 14, app::closeOverlay);
    }

    private static void confirm(Ui u, App.Overlay kind) {
        App app = u.app;
        String title, body, ok;
        Runnable run;
        if (kind == App.Overlay.CONFIRM_QUIT) {
            title = "退出本局？";
            body = "本局进度会清空并回到主菜单。";
            ok = "退出本局";
            run = app::toMenu;
        } else {
            WeaponSlot w = app.game.player.weapons.get(app.weaponIndex);
            if (kind == App.Overlay.CONFIRM_MERGE) {
                title = "合成武器？";
                body = "两把" + w.title() + "合为一把 " + Fmt.tier(w.tier + 1) + " 阶。";
                ok = "合成";
                run = app::confirmMerge;
            } else {
                title = "回收" + Data.WEAPONS[w.weapon].name + " " + Fmt.tier(w.tier) + "？";
                body = "得到 " + Rules.recyclePrice(w.weapon, w.tier) + " 星屑，回收后无法撤销。";
                ok = "回收";
                run = app::confirmRecycle;
            }
        }
        sheet(u, 360, 180);
        float x = (u.width - 360) / 2 + 22, y = (u.height - 180) / 2 + 22;
        u.p.fit(title, x, y + 14, 316, 20, Theme.INK, Painter.LEFT, true);
        u.p.paragraph(body, x, y + 50, 316, 12, Theme.DIM, Painter.LEFT);
        u.button("no", x + 110, y + 90, 90, 48, "取消", Ui.PLAIN, 15, app::closeOverlay);
        u.button("yes", x + 210, y + 90, 106, 48, ok, Ui.BAD, 15, run);
    }
}
