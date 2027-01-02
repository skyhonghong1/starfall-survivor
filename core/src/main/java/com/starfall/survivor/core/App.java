package com.starfall.survivor.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 界面导航、返回键、自动暂停、结算记录。不依赖 Android。 */
public final class App {
    public enum Screen { MENU, SELECT, RUN, STICK_SETUP }

    public enum Overlay { SETTINGS, STATS, WEAPON, CONFIRM_MERGE, CONFIRM_RECYCLE, CONFIRM_QUIT }

    public static final float INPUT_GUARD = .4f;

    public final Settings settings = new Settings();
    public final Record record = new Record();
    public final List<Overlay> overlays = new ArrayList<>();
    private final Random random;

    public Screen screen = Screen.MENU;
    private Screen beforeStick = Screen.MENU;
    public Game game;
    public int hero, difficulty = 1, weaponIndex = -1;
    public float stickDraftX, stickDraftY;
    public boolean newRecord, recordDirty, settingsDirty;
    private boolean recorded;
    private float guard;
    private String lastView = "";

    public App(Random random) {
        this.random = random;
    }

    public Overlay top() {
        return overlays.isEmpty() ? null : overlays.get(overlays.size() - 1);
    }

    /** 当前画面的标识；变化时 UI 要丢弃进行中的触摸。 */
    public String view() {
        String v = screen.name();
        if (screen == Screen.RUN) v += ":" + game.phase;
        return v + (top() == null ? "" : ":" + top());
    }

    public boolean inputBlocked() {
        return guard > 0;
    }

    public void tick(float dt) {
        guard = Math.max(0, guard - dt);
        if (game != null && screen == Screen.RUN) {
            game.feed.update(dt);
            if (game.phase == Game.Phase.PLAYING) game.feed.updateTexts(dt);
            if (game.phase == Game.Phase.RESULT && !recorded) {
                recorded = true;
                newRecord = record.submit(game.wave, game.kills, game.time, game.won || game.endless);
                recordDirty |= newRecord;
            }
        }
        String v = view();
        if (!v.equals(lastView)) {
            boolean popup = v.equals("RUN:UPGRADE") || v.equals("RUN:SHOP") || v.equals("RUN:RESULT");
            if (popup && lastView.equals("RUN:PLAYING")) guard = INPUT_GUARD;
            lastView = v;
        }
    }

    public void showSelect() {
        screen = Screen.SELECT;
        overlays.clear();
    }

    public void startRun() {
        game = new Game(hero, difficulty, settings, random);
        screen = Screen.RUN;
        overlays.clear();
        recorded = newRecord = false;
    }

    public void toMenu() {
        game = null;
        screen = Screen.MENU;
        overlays.clear();
    }

    public void continueEndless() {
        if (game != null && game.continueEndless()) recorded = newRecord = false;
    }

    public void open(Overlay o) {
        if (o == Overlay.SETTINGS && screen == Screen.RUN) game.pause();
        if (top() != o) overlays.add(o);
    }

    public void closeOverlay() {
        if (!overlays.isEmpty()) overlays.remove(overlays.size() - 1);
    }

    public void openWeapon(int index) {
        weaponIndex = index;
        open(Overlay.WEAPON);
    }

    public void confirmMerge() {
        Shop.merge(game.player, weaponIndex, game.feed);
        game.sound(Sfx.MERGE);
        overlays.clear();
    }

    public void confirmRecycle() {
        if (Shop.recycle(game.player, weaponIndex, game.feed)) game.sound(Sfx.RECYCLE);
        overlays.clear();
    }

    public boolean buy(int i) {
        Shop.Result r = game.shop.buy(game.player, i, game.feed);
        if (r == Shop.Result.OK) game.sound(Sfx.BUY);
        else if (r == Shop.Result.NO_MONEY) fail(Shop.NO_MONEY_TEXT);
        else if (r == Shop.Result.SLOTS_FULL) fail(Shop.FULL_TEXT);
        return r == Shop.Result.OK;
    }

    public boolean reroll() {
        Shop.Result r = game.shop.reroll(game.player);
        if (r == Shop.Result.OK) game.sound(Sfx.REROLL);
        else if (r == Shop.Result.NO_MONEY) fail(Shop.NO_MONEY_TEXT);
        else if (r == Shop.Result.ALL_LOCKED) fail(Shop.ALL_LOCKED_TEXT);
        return r == Shop.Result.OK;
    }

    public void lock(int i) {
        if (!game.shop.toggleLock(i)) return;
        Shop.Offer o = game.shop.offers[i];
        game.sound(o.locked ? Sfx.LOCK : Sfx.UNLOCK);
        game.feed.toast((o.locked ? "已锁定：" : "已解锁：") + o.name());
    }

    private void fail(String text) {
        game.feed.toast(text, true);
        game.sound(Sfx.ERROR);
    }

    public void openStickSetup() {
        beforeStick = screen;
        screen = Screen.STICK_SETUP;
        overlays.clear();
        stickDraftX = settings.stickRatioX();
        stickDraftY = settings.stickRatioY();
    }

    public void moveStickDraft(float ratioX, float ratioY) {
        stickDraftX = Math.max(.06f, Math.min(.5f, ratioX));
        stickDraftY = Math.max(.2f, Math.min(.86f, ratioY));
    }

    public void resetStickDraft() {
        stickDraftX = .095f;
        stickDraftY = .80f;
        settings.stickX = settings.stickY = -1;
        settingsDirty = true;
    }

    public void closeStickSetup(boolean save) {
        if (save) {
            settings.stickX = stickDraftX;
            settings.stickY = stickDraftY;
            settings.fixedStick = true;
            settingsDirty = true;
        }
        screen = beforeStick;
        open(Overlay.SETTINGS);
    }

    /** 切后台、失焦、竖屏时调用。 */
    public void autoPause() {
        if (screen == Screen.RUN) game.pause();
    }

    /** 返回 false 表示应退出应用。 */
    public boolean back() {
        if (!overlays.isEmpty()) {
            closeOverlay();
            return true;
        }
        switch (screen) {
            case STICK_SETUP:
                closeStickSetup(false);
                return true;
            case SELECT:
                screen = Screen.MENU;
                return true;
            case RUN:
                if (game.phase == Game.Phase.PLAYING) game.pause();
                else if (game.phase == Game.Phase.PAUSED) game.resume();
                else if (game.phase == Game.Phase.RESULT) toMenu();
                else open(Overlay.SETTINGS);
                return true;
            default:
                return false;
        }
    }
}
