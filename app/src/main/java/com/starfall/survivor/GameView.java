package com.starfall.survivor;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import com.starfall.survivor.core.App;
import com.starfall.survivor.core.Game;
import com.starfall.survivor.core.Sfx;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Random;

/** 帧循环、固定步长模拟、安全区换算与触摸分发。 */
final class GameView extends View {
    private static final float STEP = 1f / 60;

    final App app = new App(new Random());
    private final Store store;
    private final SoundPlayer player = new SoundPlayer();
    private final Ui ui;
    private final Vibrator vibrator;
    private float unit = 1, accumulator;
    private int insetLeft, insetTop, insetRight, insetBottom;
    private long last;
    private boolean resumed, touched;
    private Game seenGame;
    private int seenVibrations;

    GameView(Context context) {
        super(context);
        store = new Store(context);
        store.load(app);
        Painter painter = new Painter(
                Typeface.createFromAsset(context.getAssets(), "fonts/starfall-regular.otf"),
                Typeface.createFromAsset(context.getAssets(), "fonts/starfall-bold.otf"));
        Sprites sprites = new Sprites();
        for (String name : Sprites.NAMES) {
            try (InputStream in = context.getAssets().open("sprites/" + name + ".webp")) {
                sprites.put(name, BitmapFactory.decodeStream(in));
            } catch (IOException e) {
                throw new IllegalStateException("缺少精灵图 " + name, e);
            }
        }
        ui = new Ui(app, painter, sprites, (Sfx s) -> player.synth.play(s));
        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        setFocusable(true);
    }

    void onResume() {
        resumed = true;
        last = 0;
        if (touched) player.start();
        postInvalidateOnAnimation();
    }

    void onPause() {
        resumed = false;
        lostFocus();
        player.stop();
        store.saveIfDirty(app);
    }

    void lostFocus() {
        ui.cancel();
        app.autoPause();
    }

    boolean back() {
        ui.cancel();
        boolean handled = app.back();
        invalidate();
        return handled;
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        insetLeft = insetTop = insetRight = insetBottom = 0;
        if (Build.VERSION.SDK_INT >= 28) {
            DisplayCutout cutout = insets.getDisplayCutout();
            if (cutout != null) {
                insetLeft = cutout.getSafeInsetLeft();
                insetTop = cutout.getSafeInsetTop();
                insetRight = cutout.getSafeInsetRight();
                insetBottom = cutout.getSafeInsetBottom();
            }
        }
        layoutUi();
        return insets;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldWidth, int oldHeight) {
        layoutUi();
        if (h > w) app.autoPause();
    }

    private void layoutUi() {
        int w = getWidth() - insetLeft - insetRight, h = getHeight() - insetTop - insetBottom;
        if (w <= 0 || h <= 0) return;
        unit = h > w ? w / 390f : Math.min(w / 844f, h / 390f);
        ui.size(w / unit, h / unit);
        if (Build.VERSION.SDK_INT >= 29) {
            // 左下摇杆区排除系统返回手势（系统限制每侧 200dp）
            int tall = Math.min(h, Math.round(200 * getResources().getDisplayMetrics().density));
            Rect zone = new Rect(0, getHeight() - tall, insetLeft + Math.round(120 * unit), getHeight());
            setSystemGestureExclusionRects(Collections.singletonList(zone));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0 : Math.min(.1f, (now - last) / 1000f);
        last = now;
        advance(dt);
        canvas.drawColor(Theme.VOID);
        canvas.save();
        canvas.translate(insetLeft, insetTop);
        canvas.scale(unit, unit);
        ui.p.canvas = canvas;
        ui.draw();
        canvas.restore();
        if (resumed) postInvalidateOnAnimation();
    }

    private void advance(float dt) {
        ui.update(dt);
        Game game = app.game;
        if (game != seenGame) {
            seenGame = game;
            seenVibrations = game == null ? 0 : game.vibrations;
            accumulator = 0;
        }
        if (game != null && app.screen == App.Screen.RUN && game.phase == Game.Phase.PLAYING && !ui.portrait()) {
            accumulator += dt * game.speed;
            while (accumulator >= STEP && game.phase == Game.Phase.PLAYING) {
                game.update(STEP, ui.stick.vx, ui.stick.vy);
                accumulator -= STEP;
            }
        } else {
            accumulator = 0;
        }
        player.synth.volumes(app.settings.sfxMuted ? 0 : app.settings.sfxVolume,
                app.settings.musicMuted ? 0 : app.settings.musicVolume);
        boolean inRun = game != null && app.screen == App.Screen.RUN;
        player.synth.music(inRun && game.phase != Game.Phase.PAUSED, inRun ? game.wave : 1,
                inRun && game.boss() != null);
        if (game != null) {
            while (!game.sounds.isEmpty()) player.synth.play(game.sounds.poll());
            if (game.vibrations != seenVibrations) {
                seenVibrations = game.vibrations;
                vibrate();
            }
        }
        store.saveIfDirty(app);
    }

    private void vibrate() {
        if (vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }

    private float uiX(float px) {
        return (px - insetLeft) / unit;
    }

    private float uiY(float px) {
        return (px - insetTop) / unit;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!touched) {
            touched = true;
            player.start();
        }
        int action = e.getActionMasked(), index = e.getActionIndex();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            ui.down(e.getPointerId(index), uiX(e.getX(index)), uiY(e.getY(index)));
        } else if (action == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < e.getPointerCount(); i++) {
                ui.move(e.getPointerId(i), uiX(e.getX(i)), uiY(e.getY(i)));
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            ui.up(e.getPointerId(index), uiX(e.getX(index)), uiY(e.getY(index)));
        } else if (action == MotionEvent.ACTION_CANCEL) {
            ui.cancel();
        }
        return true;
    }
}
