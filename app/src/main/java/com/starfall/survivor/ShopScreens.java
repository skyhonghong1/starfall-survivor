package com.starfall.survivor;

import com.starfall.survivor.core.App;
import com.starfall.survivor.core.Data;
import com.starfall.survivor.core.Fmt;
import com.starfall.survivor.core.Game;
import com.starfall.survivor.core.Mod;
import com.starfall.survivor.core.Player;
import com.starfall.survivor.core.Shop;
import com.starfall.survivor.core.Stat;
import com.starfall.survivor.core.StatPanel;
import com.starfall.survivor.core.WeaponSlot;

/** 升级三选一与补给站。 */
final class ShopScreens {
    private ShopScreens() {}

    static String preview(Player player, Mod m) {
        float now = player.get(m.stat);
        float next = Math.max(m.stat.floor, Math.min(m.stat.cap, now + m.value));
        float k = m.stat.percent ? 100 : 1;
        String unit = m.stat.percent || m.stat == Stat.LUCK ? "%" : "";
        return m.stat.label + " " + Fmt.number(now * k) + unit + " → " + Fmt.number(next * k) + unit;
    }

    static void upgrade(Ui u) {
        Painter p = u.p;
        App app = u.app;
        Game g = app.game;
        u.stars();
        float ox = u.ox, oy = u.oy;
        p.facet(ox + 16, oy + 16, 168, 358, 10, Theme.HULL);
        for (int i = 0; i < 3; i++) {
            final int n = i;
            u.button("tab" + i, ox + 24 + i * 52, oy + 24, 48, 36, StatPanel.GROUPS[i],
                    u.statTab == i ? Ui.SELECTED : Ui.PLAIN, 12, () -> u.statTab = n);
        }
        Overlays.statGroup(u, g.player, u.statTab, ox + 26, oy + 80, 148, 22);
        p.text("升到 " + g.player.level + " 级，选一项强化", ox + 200, oy + 32, 20, Theme.INK, Painter.LEFT, true);
        p.text("还可选 " + g.player.pending + " 次", ox + 200, oy + 60, 12, Theme.DIM, Painter.LEFT, false);
        u.gearButton(ox + 788, oy + 16);
        int n = g.choices.size();
        float w = (628 - (n - 1) * 10) / n;
        for (int i = 0; i < n; i++) {
            final int index = i;
            Data.Item item = Data.UPGRADES[g.choices.get(i)];
            float x = ox + 200 + i * (w + 10), y = oy + 80 + (u.pressed("up" + i) ? 2 : 0);
            p.facet(x, y, w, 294, 10, Theme.HULL);
            p.rect(x + 10, y, w - 10, 3, Theme.RARITY[item.rarity]);
            u.rarity(item.rarity, x + 14, y + 24);
            Icons.stat(p, item.mods[0].stat, x + w / 2, y + 96, 68, Theme.RARITY[item.rarity]);
            p.fit(item.name, x + w / 2, y + 172, w - 16, 20, Theme.INK, Painter.CENTER, true);
            p.fit(Mod.describe(item.mods), x + w / 2, y + 204, w - 16, 14, Theme.INK, Painter.CENTER, false);
            p.fit(preview(g.player, item.mods[0]), x + w / 2, y + 262, w - 16, 12, Theme.DIM, Painter.CENTER, false);
            u.area("up" + i, x, oy + 80, w, 294, () -> g.choose(index));
        }
    }

    static void shop(Ui u) {
        Painter p = u.p;
        App app = u.app;
        Game g = app.game;
        Player player = g.player;
        Shop shop = g.shop;
        u.stars();
        float ox = u.ox, oy = u.oy;
        p.text("第 " + g.wave + " 波后的补给站", ox + 20, oy + 32, 20, Theme.INK, Painter.LEFT, true);
        p.diamond(ox + 662 - p.width(Integer.toString(player.coins), 24, true) - 16, oy + 32, 8, Theme.DUST);
        p.text(Integer.toString(player.coins), ox + 662, oy + 32, 24, Theme.DUST, Painter.RIGHT, true);
        u.button("stats", ox + 712, oy + 14, 64, 36, "属性", Ui.PLAIN, 13, () -> app.open(App.Overlay.STATS));
        u.gearButton(ox + 788, oy + 14);
        for (int i = 0; i < 4; i++) card(u, shop.offers[i], i, ox + 16 + i * 205, oy + 60);
        p.text("武器 " + player.weapons.size() + "/6　点一下可合成或回收", ox + 20, oy + 304, 12, Theme.DIM, Painter.LEFT, false);
        int slot = 0;
        for (int index : player.displayOrder()) {
            WeaponSlot w = player.weapons.get(index);
            float x = ox + 20 + slot * 53;
            u.weaponSlot(x, oy + 320, 48, w.weapon, w.tier, () -> app.openWeapon(index), "w" + slot);
            if (Shop.canMerge(player, index)) p.frame(x - 1, oy + 319, 50, 50, 2, Theme.OK);
            slot++;
        }
        for (; slot < 6; slot++) u.weaponSlot(ox + 20 + slot * 53, oy + 320, 48, -1, 0, null, null);
        u.button("reroll", ox + 482, oy + 320, 124, 48, "刷新  ◆ " + shop.rerollCost(), Ui.PLAIN, 14, () -> {
            if (!app.reroll()) u.shake("reroll");
        });
        u.button("next", ox + 618, oy + 320, 208, 48, "开始第 " + (g.wave + 1) + " 波", Ui.GO, 16, g::nextWave);
    }

    private static void card(Ui u, Shop.Offer o, int i, float x, float y) {
        Painter p = u.p;
        App app = u.app;
        Player player = app.game.player;
        String id = "buy" + i;
        x += u.shakeOffset(id);
        int color = Theme.RARITY[o.rarity];
        p.facet(x, y, 197, 232, 10, o.locked ? Theme.RAISED : Theme.HULL);
        p.rect(x + 10, y, 187, 3, color);
        u.rarity(o.rarity, x + 12, y + 22);
        String kind, desc;
        if (o.weapon) {
            Data.Weapon w = Data.WEAPONS[o.index];
            WeaponSlot s = new WeaponSlot(o.index, o.tier);
            Icons.weapon(p, o.index, x + 170, y + 30, 34, color);
            kind = "武器 · " + Fmt.tier(o.tier) + "阶";
            desc = "伤害 " + Fmt.number(s.damage(player)) + "　冷却 " + Fmt.number(s.cooldownTime(player)) + " 秒\n"
                    + "射程 " + Math.round(s.range(player)) + (w.pierce > 0 ? "　穿透 " + w.pierce : "");
        } else {
            Data.Item item = Data.ITEMS[o.index];
            Icons.stat(p, item.mods[0].stat, x + 170, y + 30, 30, color);
            kind = "道具";
            desc = Mod.describe(item.mods);
        }
        p.fit(o.name(), x + 12, y + 62, 173, 17, Theme.INK, Painter.LEFT, true);
        p.text(kind, x + 12, y + 88, 12, Theme.DIM, Painter.LEFT, false);
        p.paragraph(desc, x + 12, y + 112, 173, 12, Theme.INK, Painter.LEFT);
        if (o.sold) {
            p.rect(x, y + 4, 197, 162, Theme.alpha(Theme.HULL, .72f));
            p.text("卖完了～", x + 98, y + 196, 16, Theme.OK, Painter.CENTER, true);
            return;
        }
        boolean afford = player.coins >= o.cost;
        u.button(id, x + 10, y + 172, 123, 48, "", afford ? Ui.GO : Ui.PLAIN, 15, () -> {
            if (!app.buy(i)) u.shake(id);
        });
        p.text("购买 " + o.cost, x + 71 + u.shakeOffset(id), y + 196, 15, afford ? Theme.ON_DUST : Theme.DIM,
                Painter.CENTER, true);
        u.button("lock" + i, x + 139, y + 172, 48, 48, "", o.locked ? Ui.LOCKED : Ui.PLAIN, 12, () -> app.lock(i));
        Icons.lock(p, x + 163, y + 198, o.locked ? Theme.ON_SIGNAL : Theme.INK);
    }
}
