package com.starfall.survivor;

import com.starfall.survivor.core.App;
import com.starfall.survivor.core.Data;
import com.starfall.survivor.core.Game;
import com.starfall.survivor.core.Hold;
import com.starfall.survivor.core.Sfx;
import com.starfall.survivor.core.Stick;

import java.util.ArrayList;
import java.util.List;

/** 即时模式界面：每帧重画并登记可点区域；处理多指、摇杆、长按与拖动。 */
final class Ui {
    static final float MIN_TOUCH = 48;
    static final int PLAIN = 0, GO = 1, BAD = 2, SELECTED = 3, ON = 4, LOCKED = 5;

    interface Drag {
        void at(float x, float y);
    }

    private static final class Hit {
        String id;
        float x, y, w, h;
        Runnable click;
        Drag drag;
        boolean hold;
    }

    private static final class Pointer {
        int id;
        String hit;
        Drag drag;
        boolean stick, hold;
    }

    final App app;
    final Painter p;
    final Sprites sprites;
    final Stick stick = new Stick();
    final Hold hold = new Hold();
    final Audio audio;
    float width = 844, height = 390, clock;
    /** 界面内容（844×390）在画布中的偏移。 */
    float ox, oy;
    int statTab;
    private String shakeId;
    private float shakeTime;
    private final List<Hit> hits = new ArrayList<>();
    private final List<Pointer> pointers = new ArrayList<>();
    private String lastView = "";
    private float fade;

    interface Audio {
        void play(Sfx s);
    }

    Ui(App app, Painter p, Sprites sprites, Audio audio) {
        this.app = app;
        this.p = p;
        this.sprites = sprites;
        this.audio = audio;
    }

    void size(float w, float h) {
        width = w;
        height = h;
    }

    boolean portrait() {
        return height > width;
    }

    // ------------------------------------------------------------ 帧

    void update(float dt) {
        clock += dt;
        shakeTime = Math.max(0, shakeTime - dt);
        fade = Math.max(0, fade - dt);
        app.tick(dt);
        String view = app.view();
        if (!view.equals(lastView)) {
            // 画面切换后只认新按下的手指
            pointers.clear();
            stick.release();
            hold.release();
            // 换屏淡入 180ms；暂停/继续回战场也一样
            fade = app.settings.reducedMotion ? 0 : .18f;
            lastView = view;
        }
        if (hold.update(dt) && app.game != null) app.game.requestSkipShop();
    }

    void draw() {
        hits.clear();
        if (portrait()) {
            Screens.rotate(this);
            return;
        }
        ox = (width - 844) / 2;
        oy = (height - 390) / 2;
        switch (app.screen) {
            case MENU:
                Screens.menu(this);
                break;
            case SELECT:
                Screens.select(this);
                break;
            case STICK_SETUP:
                Screens.stickSetup(this);
                break;
            default:
                Game g = app.game;
                if (g.phase == Game.Phase.PLAYING) Battle.draw(this, true);
                else if (g.phase == Game.Phase.PAUSED) Screens.pause(this);
                else if (g.phase == Game.Phase.UPGRADE) ShopScreens.upgrade(this);
                else if (g.phase == Game.Phase.SHOP) ShopScreens.shop(this);
                else Screens.result(this);
        }
        for (int i = 0; i < app.overlays.size(); i++) {
            barrier();
            Overlays.draw(this, app.overlays.get(i));
        }
        if (app.game != null && app.screen == App.Screen.RUN) Battle.toasts(this);
        if (fade > 0) p.rect(0, 0, width, height, Theme.alpha(Theme.VOID, fade / .18f));
    }

    /** 弹窗：遮住下层，下层不可点。 */
    void barrier() {
        p.rect(0, 0, width, height, Theme.VEIL);
        hits.clear();
    }

    // ------------------------------------------------------------ 控件

    void area(String id, float x, float y, float w, float h, Runnable click) {
        Hit hit = new Hit();
        hit.id = id;
        hit.x = x;
        hit.y = y;
        hit.w = w;
        hit.h = h;
        hit.click = click;
        hits.add(hit);
    }

    void drag(String id, float x, float y, float w, float h, Drag drag) {
        area(id, x, y, w, h, null);
        hits.get(hits.size() - 1).drag = drag;
    }

    void holdArea(String id, float x, float y, float w, float h) {
        area(id, x, y, w, h, null);
        hits.get(hits.size() - 1).hold = true;
    }

    boolean pressed(String id) {
        for (Pointer pt : pointers) if (id.equals(pt.hit)) return true;
        return false;
    }

    void shake(String id) {
        shakeId = id;
        shakeTime = .28f;
    }

    float shakeOffset(String id) {
        if (!id.equals(shakeId) || shakeTime <= 0 || app.settings.reducedMotion) return 0;
        return (float) Math.sin(shakeTime * 60) * 6;
    }

    void button(String id, float x, float y, float w, float h, String label, int style, float size, Runnable click) {
        int bg = Theme.RAISED, fg = Theme.INK;
        if (style == GO) {
            bg = Theme.DUST;
            fg = Theme.ON_DUST;
        } else if (style == BAD) {
            bg = Theme.DANGER;
            fg = Theme.ON_DANGER;
        } else if (style == SELECTED) {
            bg = Theme.INK;
            fg = Theme.VOID;
        } else if (style == ON) {
            bg = Theme.SIGNAL;
            fg = Theme.ON_SIGNAL;
        } else if (style == LOCKED) {
            bg = Theme.OK;
            fg = Theme.ON_SIGNAL;
        }
        float dy = pressed(id) ? 2 : 0;
        float dx = shakeOffset(id);
        p.facet(x + dx, y + dy, w, h, 9, bg);
        if (pressed(id)) p.facet(x + dx, y + dy, w, h, 9, 0x22FFFFFF);
        if (label.length() > 0) p.fit(label, x + w / 2 + dx, y + h / 2 + dy, w - 8, size, fg, Painter.CENTER, true);
        area(id, x, y, w, h, click);
    }

    void gearButton(float x, float y) {
        button("gear", x, y, 40, 36, "", PLAIN, 14, () -> app.open(App.Overlay.SETTINGS));
        Icons.gear(p, x + 20, y + 18, 24, Theme.INK);
    }

    void weaponSlot(float x, float y, float s, int weapon, int tier, Runnable click, String id) {
        if (weapon < 0) {
            p.frame(x, y, s, s, 1, Theme.LINE);
            return;
        }
        p.facet(x, y, s, s, 6, Theme.RAISED);
        p.rect(x, y + s - 3, s - 6, 3, Theme.RARITY[tier]);
        Icons.weapon(p, weapon, x + s / 2, y + s / 2 - 2, s * .62f, Theme.INK);
        p.text(com.starfall.survivor.core.Fmt.tier(tier), x + s - 3, y + s - 10, 9, Theme.RARITY[tier], Painter.RIGHT, true);
        if (click != null) area(id, x, y, s, s, click);
    }

    void rarity(int r, float x, float y) {
        for (int i = 0; i <= r; i++) p.diamond(x + 4 + i * 9, y, 4, Theme.RARITY[r]);
        p.text(Data.RARITY[r], x + 12 + r * 9, y, 11, Theme.RARITY[r], Painter.LEFT, false);
    }

    void stars() {
        p.rect(0, 0, width, height, Theme.VOID);
        for (int i = 0; i < 46; i++) {
            float x = (i * 197) % width, y = (i * 131 + i * i * 7) % height;
            p.diamond(x, y, i % 9 == 0 ? 2.2f : 1.4f, Theme.alpha(0xFF8C86C9, .25f + (i % 4) * .14f));
        }
    }

    // ------------------------------------------------------------ 触摸

    private Hit find(float x, float y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x >= h.x && x <= h.x + h.w && y >= h.y && y <= h.y + h.h) return h;
        }
        // 小控件按 48dp 扩大热区
        Hit best = null;
        float bestD = Float.MAX_VALUE;
        for (Hit h : hits) {
            float ex = Math.max(0, (MIN_TOUCH - h.w) / 2), ey = Math.max(0, (MIN_TOUCH - h.h) / 2);
            if (x < h.x - ex || x > h.x + h.w + ex || y < h.y - ey || y > h.y + h.h + ey) continue;
            float d = (float) Math.hypot(x - h.x - h.w / 2, y - h.y - h.h / 2);
            if (d < bestD) {
                best = h;
                bestD = d;
            }
        }
        return best;
    }

    void down(int id, float x, float y) {
        if (portrait() || app.inputBlocked()) return;
        Pointer pt = new Pointer();
        pt.id = id;
        Hit h = find(x, y);
        if (h != null) {
            pt.hit = h.id;
            pt.drag = h.drag;
            if (h.hold) {
                pt.hold = true;
                hold.press();
            }
            if (h.drag != null) h.drag.at(x, y);
        } else if (app.screen == App.Screen.RUN && app.game.phase == Game.Phase.PLAYING
                && app.top() == null && x < width / 2 && !stick.active) {
            pt.stick = true;
            stick.press(x, y, app.settings.fixedStick, app.settings.stickRatioX() * width,
                    app.settings.stickRatioY() * height);
        }
        pointers.add(pt);
    }

    void move(int id, float x, float y) {
        for (Pointer pt : pointers) {
            if (pt.id != id) continue;
            if (pt.stick) stick.move(x, y);
            else if (pt.drag != null) pt.drag.at(x, y);
            else if (pt.hit != null) {
                Hit h = find(x, y);
                if (h == null || !h.id.equals(pt.hit)) {
                    if (pt.hold) hold.release();
                    pt.hit = null;
                }
            }
        }
    }

    void up(int id, float x, float y) {
        for (int i = pointers.size() - 1; i >= 0; i--) {
            Pointer pt = pointers.get(i);
            if (pt.id != id) continue;
            pointers.remove(i);
            if (pt.stick) {
                stick.release();
                return;
            }
            if (pt.hold) {
                if (pt.hit != null && hold.release() && app.game != null) app.game.feed.toast("长按跳过商店");
                return;
            }
            if (pt.hit == null) return;
            Hit h = find(x, y);
            if (h != null && h.id.equals(pt.hit) && h.click != null) {
                audio.play(Sfx.CLICK);
                h.click.run();
            }
        }
    }

    void cancel() {
        pointers.clear();
        stick.release();
        hold.release();
    }
}
