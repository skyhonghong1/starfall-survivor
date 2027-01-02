package com.starfall.survivor;

import com.starfall.survivor.core.App;
import com.starfall.survivor.core.Data;
import com.starfall.survivor.core.Fmt;
import com.starfall.survivor.core.Game;
import com.starfall.survivor.core.Mod;
import com.starfall.survivor.core.Player;
import com.starfall.survivor.core.Stick;
import com.starfall.survivor.core.WeaponSlot;

/** 主菜单、选角、暂停、结算、摇杆放置、竖屏提示。 */
final class Screens {
    private Screens() {}

    static void rotate(Ui u) {
        Painter p = u.p;
        p.rect(0, 0, u.width, u.height, Theme.VOID);
        float cx = u.width / 2, cy = u.height / 2;
        p.frame(cx - 40, cy - 66, 80, 46, 3, Theme.DUST);
        p.text("请旋转至横屏", cx, cy + 16, 22, Theme.INK, Painter.CENTER, true);
        p.text("战斗已暂停，转回后点“继续战斗”", cx, cy + 48, 12, Theme.DIM, Painter.CENTER, false);
    }

    static void menu(Ui u) {
        Painter p = u.p;
        App app = u.app;
        u.stars();
        float x = u.ox + 64, y = u.oy;
        p.text("星屑", x, y + 76, 54, Theme.INK, Painter.LEFT, true);
        p.text("幸存者", x, y + 136, 54, Theme.INK, Painter.LEFT, true);
        p.text("走位、收集、构筑。撑过 20 波。", x, y + 186, 13, Theme.DIM, Painter.LEFT, false);
        u.button("start", x, y + 250, 168, 56, "开始战斗", Ui.GO, 18, app::showSelect);
        u.button("settings", x + 180, y + 254, 100, 48, "设置", Ui.PLAIN, 15, () -> app.open(App.Overlay.SETTINGS));
        p.text(app.record.summary(), x, y + 356, 12, Theme.DIM, Painter.LEFT, false);
        p.text("v2.0.1", u.ox + 820, y + 370, 12, Theme.DIM, Painter.RIGHT, false);
        float cx = u.ox + 645, cy = y + 180;
        p.poly(new float[] {cx, cy - 132, cx + 132, cy, cx, cy + 132, cx - 132, cy}, Theme.LINE, 1, false, true);
        p.sprite(u.sprites.get("player", Data.HEROES[app.hero].tint), cx, cy, 230, 1);
    }

    static void select(Ui u) {
        Painter p = u.p;
        App app = u.app;
        u.stars();
        float ox = u.ox, oy = u.oy;
        u.button("back", ox + 24, oy + 16, 64, 36, "返回", Ui.PLAIN, 13, app::back);
        p.text("选择英雄", ox + 108, oy + 34, 20, Theme.INK, Painter.LEFT, true);
        for (int i = 0; i < 6; i++) {
            final int n = i;
            Data.Hero h = Data.HEROES[i];
            float x = ox + 24 + (i % 3) * 150, y = oy + 68 + (i / 3) * 155;
            boolean on = app.hero == i;
            p.facet(x, y, 140, 145, 10, on ? Theme.RAISED : Theme.HULL);
            if (on) p.rect(x, y + 141, 130, 4, h.tint);
            p.sprite(u.sprites.get("player", h.tint), x + 70, y + 62, 84, 1);
            p.text(h.name, x + 70, y + 124, 14, Theme.INK, Painter.CENTER, true);
            u.area("hero" + i, x, y, 140, 145, () -> app.hero = n);
        }
        Data.Hero h = Data.HEROES[app.hero];
        float x = ox + 484, y = oy + 16;
        p.facet(x, y, 340, 358, 10, Theme.HULL);
        p.sprite(u.sprites.get("player", h.tint), x + 52, y + 56, 80, 1);
        p.text(h.name, x + 104, y + 44, 20, h.tint, Painter.LEFT, true);
        Icons.weapon(p, h.weapon, x + 114, y + 74, 20, Theme.DUST);
        p.text(Data.WEAPONS[h.weapon].name, x + 130, y + 74, 12, Theme.DUST, Painter.LEFT, false);
        p.paragraph(Mod.describe(h.mods), x + 16, y + 122, 308, 13, Theme.INK, Painter.LEFT);
        for (int i = 0; i < 3; i++) {
            final int n = i;
            u.button("diff" + i, x + 16 + i * 104, y + 180, 100, 44, Data.DIFFICULTIES[i].name,
                    app.difficulty == i ? Ui.SELECTED : Ui.PLAIN, 15, () -> app.difficulty = n);
        }
        Data.Difficulty d = Data.DIFFICULTIES[app.difficulty];
        p.fit("敌人血量 ×" + d.hp + "　伤害 ×" + d.damage + "　星屑 ×" + d.reward, x + 16, y + 246, 308, 12,
                Theme.DIM, Painter.LEFT, false);
        u.button("launch", x + 16, y + 286, 308, 56, "出击", Ui.GO, 18, app::startRun);
    }

    static void weapons(Ui u, Player player, float x, float y, float size) {
        int i = 0;
        for (int index : player.displayOrder()) {
            WeaponSlot w = player.weapons.get(index);
            u.weaponSlot(x + i++ * (size + 5), y, size, w.weapon, w.tier, null, null);
        }
    }

    static void pause(Ui u) {
        Painter p = u.p;
        App app = u.app;
        Game g = app.game;
        Battle.draw(u, false);
        p.rect(0, 0, u.width, u.height, Theme.VEIL);
        float x = u.ox + 40, y = u.oy;
        p.text("已暂停", x, y + 90, 32, Theme.INK, Painter.LEFT, true);
        p.text("第 " + g.wave + " 波" + (g.endless ? " ∞" : "") + "，剩余 " + (int) Math.ceil(g.waveTime) + " 秒",
                x, y + 126, 13, Theme.DIM, Painter.LEFT, false);
        u.button("resume", x, y + 164, 200, 52, "继续战斗", Ui.GO, 16, g::resume);
        u.button("settings", x, y + 228, 200, 48, "设置", Ui.PLAIN, 15, () -> app.open(App.Overlay.SETTINGS));
        u.button("quit", x, y + 288, 200, 48, "退出本局", Ui.BAD, 15, () -> app.open(App.Overlay.CONFIRM_QUIT));
        float px = u.ox + 264, py = u.oy + 20;
        p.facet(px, py, 556, 350, 10, Theme.HULL);
        p.text("当前构筑", px + 16, py + 22, 15, Theme.INK, Painter.LEFT, true);
        Overlays.statColumns(u, g.player, px + 16, py + 50, 524);
        weapons(u, g.player, px + 16, py + 290, 40);
        p.text("持有道具 " + g.player.itemCount + " 件", px + 540, py + 310, 12, Theme.DIM, Painter.RIGHT, false);
    }

    static void result(Ui u) {
        Painter p = u.p;
        App app = u.app;
        Game g = app.game;
        u.stars();
        float x = u.ox + 40, y = u.oy;
        boolean won = g.won;
        p.text(won ? "星域航线已恢复！" : "本次信号中断", x, y + 48, 28, won ? Theme.DUST : Theme.HIT, Painter.LEFT, true);
        p.paragraph(won ? "你已完成标准模式。可以重开一局，或带着当前构筑进入无尽星域。"
                : "没有永久成长损失，下一局会从完全公平的状态重新开始。", x, y + 82, 300, 12, Theme.DIM, Painter.LEFT);
        p.sprite(u.sprites.get("player", g.player.hero.tint), x + 50, y + 180, 104, 1);
        p.text(app.newRecord ? "刷新最佳记录" : "未刷新最佳记录", x + 116, y + 156, 14,
                app.newRecord ? Theme.OK : Theme.DIM, Painter.LEFT, true);
        p.fit(app.record.summary(), x + 116, y + 182, 210, 11, Theme.DIM, Painter.LEFT, false);
        p.text("本局武器", x, y + 250, 12, Theme.DIM, Painter.LEFT, false);
        weapons(u, g.player, x, y + 264, 38);
        String[][] stats = {
            {"抵达波次", Integer.toString(g.wave)}, {"总击杀", Integer.toString(g.kills)},
            {"存活时间", Fmt.time(g.time)}, {"造成伤害", Long.toString(Math.round((double) g.dealt))},
            {"承受伤害", Long.toString(Math.round((double) g.taken))}, {"角色等级", Integer.toString(g.player.level)},
            {"持有道具总数", Integer.toString(g.player.itemCount)}, {"剩余星屑", Integer.toString(g.player.coins)}};
        for (int i = 0; i < 8; i++) {
            float bx = u.ox + 364 + (i % 2) * 224, by = y + 24 + (i / 2) * 68;
            p.facet(bx, by, 216, 60, 10, Theme.HULL);
            p.text(stats[i][0], bx + 14, by + 16, 12, Theme.DIM, Painter.LEFT, false);
            p.text(stats[i][1], bx + 14, by + 40, 22, Theme.INK, Painter.LEFT, true);
        }
        float bx = u.ox + 364;
        u.button("menu", bx, y + 316, 120, 52, "回主菜单", Ui.PLAIN, 15, app::toMenu);
        boolean endless = won && !g.endless;
        u.button("retry", bx + 132, y + 316, endless ? 120 : 308, 52, "重开", endless ? Ui.PLAIN : Ui.GO, 16, app::startRun);
        if (endless) u.button("endless", bx + 264, y + 316, 176, 52, "继续无尽", Ui.GO, 16, app::continueEndless);
    }

    static void stickSetup(Ui u) {
        Painter p = u.p;
        App app = u.app;
        p.rect(0, 0, u.width, u.height, Theme.FIELD);
        p.text("把摇杆拖到顺手的位置", u.width / 2, 32, 15, Theme.INK, Painter.CENTER, true);
        u.drag("place", 0, 0, u.width, u.height,
                (x, y) -> app.moveStickDraft(x / u.width, y / u.height));
        float x = app.stickDraftX * u.width, y = app.stickDraftY * u.height;
        p.circle(x, y, Stick.RADIUS, 0x22FFC857);
        p.ring(x, y, Stick.RADIUS, 3, Theme.DUST);
        p.text("拖动", x, y, 13, Theme.INK, Painter.CENTER, false);
        float bx = u.width - 344, by = u.height - 72;
        u.button("cancel", bx, by, 90, 48, "取消", Ui.PLAIN, 15, () -> app.closeStickSetup(false));
        u.button("default", bx + 100, by, 100, 48, "恢复默认", Ui.PLAIN, 15, app::resetStickDraft);
        u.button("save", bx + 210, by, 110, 48, "保存位置", Ui.GO, 15, () -> app.closeStickSetup(true));
    }
}
