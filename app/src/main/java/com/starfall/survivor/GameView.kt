package com.starfall.survivor

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import com.starfall.survivor.audio.AudioEngine
import com.starfall.survivor.core.Data
import com.starfall.survivor.core.Game
import com.starfall.survivor.core.GameEvents
import com.starfall.survivor.core.GainInfo
import com.starfall.survivor.core.Screen
import com.starfall.survivor.core.Weapon
import com.starfall.survivor.render.SpriteBank
import com.starfall.survivor.render.WorldRenderer
import com.starfall.survivor.ui.Box
import com.starfall.survivor.ui.CanvasKit
import com.starfall.survivor.ui.Layout
import com.starfall.survivor.ui.Overlay
import com.starfall.survivor.ui.Theme
import com.starfall.survivor.ui.ToastMsg
import com.starfall.survivor.ui.UiDraw
import kotlin.math.hypot
import kotlin.math.min

class GameView(context: Context) : View(context), GameEvents {
    val engine = Game(events = this)
    val sprites = SpriteBank()
    val audio = AudioEngine()
    val worldRenderer = WorldRenderer(sprites)
    val uiDraw = UiDraw(this)
    private lateinit var prefs: SharedPreferences

    var k = 1f
        private set
    var vw = 844f
        private set
    var L = Layout(844f)
    val bootMs: Long = SystemClock.uptimeMillis()

    // ---- ui state (read by UiDraw) ----
    val overlays = ArrayList<Overlay>()
    val toasts = ArrayList<ToastMsg>()
    var stateEnteredAt: Long = 0L
    var uiId: Int = -1
        private set
    var uiControl: String? = null
        private set
    var pressedControl: String? = null
        private set
    var gainBanner: GainInfo? = null
        private set
    var gainShownAt: Long = 0L
        private set
    var shakeOffer: Int = -1
        private set
    var shakeAt: Long = 0L
        private set
    var shakeRerollAt: Long = 0L
        private set
    var joyActive: Boolean = false
        private set
    var joyBaseX: Float = 0f
        private set
    var joyBaseY: Float = 0f
        private set
    var joyKnobX: Float = 0f
        private set
    var joyKnobY: Float = 0f
        private set
    var holdControl: String? = null
        private set
    var holdProgress: Float = 0f
        private set
    var stickSetupX: Float = 80f
        private set
    var stickSetupY: Float = 312f
        private set
    var hurtAt: Long = 0L
        private set

    // ---- input internals ----
    private var downAt: Long = 0L
    private var downX = HashMap<Int, Float>()
    private var downY = HashMap<Int, Float>()
    private var joyId = -1
    private var stickDragId = -1
    private var sliderId = -1
    private var sliderKind: String? = null
    private var holdTriggered = false

    // ---- loop internals ----
    private var loopRunning = false
    private var lastNanos = 0L
    private var acc = 0.0
    private var spritesLoaded = false
    private var audioStarted = false
    private var lastCountdownSec = -1
    private var lastTaken = 0.0

    private val frameCallback = Choreographer.FrameCallback { tNanos -> onFrame(tNanos) }

    init {
        isFocusable = true
        isClickable = true
        prefs = context.applicationContext.getSharedPreferences("starfall_v2", Context.MODE_PRIVATE)
        Theme.loadFonts(context.applicationContext)
        loadPersisted()
        engine.applyFx()
    }

    private fun loadPersisted() {
        val s = engine.settings
        s.volume = prefs.getFloat("vol", 0.45f).toDouble()
        s.mute = prefs.getBoolean("mute", false)
        s.music = prefs.getFloat("music", 0.4f).toDouble()
        s.musicMute = prefs.getBoolean("musicMute", false)
        s.shake = prefs.getBoolean("shake", true)
        s.vibration = prefs.getBoolean("vib", true)
        s.stick = prefs.getString("stick", "float") ?: "float"
        s.stickX = prefs.getFloat("stickX", -1f).toDouble()
        s.stickY = prefs.getFloat("stickY", -1f).toDouble()
        s.fx = prefs.getString("fx", "high") ?: "high"
        engine.selectedHero = prefs.getInt("hero", 0).coerceIn(0, Data.HEROES.size - 1)
        engine.selectedDiff = prefs.getInt("diff", 1).coerceIn(0, Data.DIFFICULTIES.size - 1)
        engine.best.wave = prefs.getInt("bestWave", 0)
        engine.best.kills = prefs.getInt("bestKills", 0)
        engine.best.time = prefs.getFloat("bestTime", 0f).toDouble()
        engine.best.win = prefs.getBoolean("bestWin", false)
    }

    // ===================== GameEvents =====================
    override fun tone(freq: Double, dur: Double, type: String, vol: Double, slide: Double, channel: String) {
        audio.tone(freq, dur, type, vol, slide, channel)
    }

    override fun toast(msg: String, bad: Boolean) {
        val now = SystemClock.uptimeMillis()
        toasts.add(ToastMsg(msg, bad, now))
        while (toasts.size > 8) toasts.removeAt(0)
    }

    override fun vibrate(ms: Long) {
        if (!engine.settings.vibration) return
        try {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            v?.vibrate(VibrationEffect.createOneShot(ms.coerceIn(10, 200), VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Throwable) { }
    }

    override fun stateChanged() {
        val now = SystemClock.uptimeMillis()
        stateEnteredAt = now
        uiId = -1
        uiControl = null
        pressedControl = null
        sliderId = -1
        sliderKind = null
        holdControl = null
        holdTriggered = false
        holdProgress = 0f
        resetJoystick()
        if (engine.state != Screen.LEVELUP) gainBanner = null
        if (engine.state == Screen.PLAYING) {
            lastCountdownSec = -1
            lastTaken = engine.run?.taken ?: 0.0
            hurtAt = 0L
        }
    }

    override fun saveSettings() {
        val s = engine.settings
        prefs.edit()
            .putFloat("vol", s.volume.toFloat())
            .putBoolean("mute", s.mute)
            .putFloat("music", s.music.toFloat())
            .putBoolean("musicMute", s.musicMute)
            .putBoolean("shake", s.shake)
            .putBoolean("vib", s.vibration)
            .putString("stick", s.stick)
            .putFloat("stickX", s.stickX.toFloat())
            .putFloat("stickY", s.stickY.toFloat())
            .putString("fx", s.fx)
            .putInt("hero", engine.selectedHero)
            .putInt("diff", engine.selectedDiff)
            .apply()
    }

    override fun saveBest() {
        prefs.edit()
            .putInt("bestWave", engine.best.wave)
            .putInt("bestKills", engine.best.kills)
            .putFloat("bestTime", engine.best.time.toFloat())
            .putBoolean("bestWin", engine.best.win)
            .apply()
    }

    // ===================== host hooks =====================
    fun onHostPause() {
        if (engine.state == Screen.PLAYING) engine.pauseGame()
    }

    fun onBack(): Boolean {
        if (overlays.isNotEmpty()) {
            overlays.removeAt(overlays.size - 1)
            clickTone()
            return true
        }
        if (gainBanner != null) {
            dismissGain()
            return true
        }
        return when (engine.state) {
            Screen.PLAYING -> { engine.pauseGame(); true }
            Screen.PAUSED -> { engine.resumeGame(); true }
            Screen.LEVELUP, Screen.SHOP -> { openOverlay(Overlay.Settings); true }
            Screen.RESULT, Screen.SELECT -> { engine.showMenu(); true }
            Screen.MENU -> false
        }
    }

    // ===================== view lifecycle =====================
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startLoop()
    }

    override fun onDetachedFromWindow() {
        loopRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        audio.release()
        super.onDetachedFromWindow()
    }

    private fun startLoop() {
        if (loopRunning) return
        loopRunning = true
        lastNanos = 0L
        acc = 0.0
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun onFrame(tNanos: Long) {
        if (!loopRunning) return
        val now = SystemClock.uptimeMillis()
        if (lastNanos == 0L) lastNanos = tNanos
        var dt = (tNanos - lastNanos) / 1e9
        lastNanos = tNanos
        if (dt > 0.1) dt = 0.1
        acc += dt
        var steps = 0
        while (acc >= STEP && steps < 6) {
            if (engine.state == Screen.PLAYING) {
                engine.clockMs = SystemClock.uptimeMillis()
                engine.tick(STEP)
            }
            acc -= STEP
            steps++
        }
        if (acc > STEP) acc = 0.0
        frameUpdate(now)
        invalidate()
        if (loopRunning) Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun frameUpdate(now: Long) {
        // portrait: auto pause
        if (width in 1 until height && engine.state == Screen.PLAYING) engine.pauseGame()

        // long-press skip shop
        if (uiId != -1 && uiControl == "battle.skipShop") {
            val elapsed = now - downAt
            holdControl = "battle.skipShop"
            if (elapsed >= HOLD_MS) {
                holdProgress = 1f
                if (!holdTriggered) {
                    holdTriggered = true
                    engine.requestSkipShop()
                }
            } else {
                holdProgress = (elapsed.toFloat() / HOLD_MS).coerceIn(0f, 1f)
            }
        } else {
            holdControl = null
            holdProgress = 0f
        }

        // gain banner auto dismiss
        val gb = gainBanner
        if (gb != null) {
            if (engine.state != Screen.LEVELUP) {
                gainBanner = null
            } else if (now - gainShownAt >= GAIN_BANNER_MS) {
                dismissGain()
            }
        }

        // toasts expiry
        var i = toasts.size - 1
        while (i >= 0) {
            if (now - toasts[i].at > 1700L) toasts.removeAt(i)
            i--
        }

        // overlays validity
        if (overlays.isNotEmpty()) {
            if (engine.state != Screen.SHOP) overlays.removeAll { it is Overlay.WeaponSheet }
            val p = engine.p
            if (p != null) overlays.removeAll { it is Overlay.WeaponSheet && p.weapons.none { w -> w === it.weapon } }
        }

        // countdown beep in last 5 seconds
        val run = engine.run
        if (engine.state == Screen.PLAYING && run != null && run.waveTime in 0.0001..5.0) {
            val sec = kotlin.math.ceil(run.waveTime).toInt()
            if (sec != lastCountdownSec) {
                lastCountdownSec = sec
                audio.tone(880.0, 0.06, "sine", 0.06, 0.0, "tick")
            }
        }

        // hurt tracking
        if (engine.state == Screen.PLAYING && run != null) {
            if (run.taken > lastTaken + 0.0001) hurtAt = now
            lastTaken = run.taken
        }

        // music state
        val st = engine.state
        val active = st == Screen.PLAYING || st == Screen.LEVELUP || st == Screen.SHOP || st == Screen.RESULT
        val wave = run?.wave ?: 1
        val boss = engine.boss
        audio.setMusic(active, wave, boss != null && !boss.dead)
    }

    // ===================== drawing =====================
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w in 1 until h && engine.state == Screen.PLAYING) engine.pauseGame()
        applyGestureExclusion(w, h)
    }

    /** Keeps the left-half joystick area out of the system edge-back gesture zone. */
    private fun applyGestureExclusion(w: Int, h: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || w <= 0 || h <= 0) return
        // The system caps each edge exclusion to 200dp of height, so center a 200dp strip vertically.
        val stripH = min((200f * resources.displayMetrics.density).toInt(), h)
        val top = ((h - stripH) / 2).coerceAtLeast(0)
        systemGestureExclusionRects =
            if (w > h) listOf(android.graphics.Rect(0, top, w / 2, top + stripH)) else emptyList()
    }

    override fun onDraw(canvas: Canvas) {
        if (!spritesLoaded) {
            sprites.load(context)
            spritesLoaded = true
        }
        if (width <= 0 || height <= 0) return
        if (width < height) {
            drawPortrait(canvas)
            return
        }
        k = height / 390f
        vw = width / k
        L = Layout(vw)
        canvas.save()
        canvas.scale(k, k)
        uiDraw.draw(canvas, SystemClock.uptimeMillis())
        canvas.restore()
    }

    private fun drawPortrait(canvas: Canvas) {
        val sc = width / 360f
        canvas.save()
        canvas.scale(sc, sc)
        val vwP = 360f
        val vhP = height / sc
        val kit = CanvasKit(canvas)
        kit.rect(0f, 0f, vwP, vhP, Theme.VOID)
        val cx = vwP / 2f
        val cy = vhP / 2f
        canvas.save()
        canvas.rotate(-90f, cx, cy - 80f)
        kit.roundedRect(cx - 24f, cy - 80f - 42f, 48f, 84f, 10f, Theme.STARDUST)
        kit.roundedRect(cx - 21f, cy - 80f - 39f, 42f, 78f, 8f, Theme.VOID)
        kit.line(cx - 6f, cy - 80f + 32f, cx + 6f, cy - 80f + 32f, Theme.STARDUST, 2.5f)
        canvas.restore()
        kit.text("请旋转至横屏", cx, cy + 8f, 22f, Theme.INK, true, Theme.CENTER)
        kit.text("战斗已暂停，转回后点“继续战斗”", cx, cy + 36f, 12f, Theme.INK_DIM, false, Theme.CENTER)
        canvas.restore()
    }

    // ===================== touch =====================
    override fun onTouchEvent(event: MotionEvent): Boolean {
        ensureAudio()
        val now = SystemClock.uptimeMillis()
        val kk = if (width > height) height / 390f else 1f
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                val id = event.getPointerId(idx)
                val x = event.getX(idx) / kk
                val y = event.getY(idx) / kk
                if (width > height) pointerDown(id, x, y, now)
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val id = event.getPointerId(i)
                    if (width > height) pointerMove(id, event.getX(i) / kk, event.getY(i) / kk)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                val id = event.getPointerId(idx)
                val x = event.getX(idx) / kk
                val y = event.getY(idx) / kk
                pointerUp(id, x, y, now)
            }
            MotionEvent.ACTION_CANCEL -> cancelTouch()
        }
        return true
    }

    private fun ensureAudio() {
        if (audioStarted) return
        audioStarted = true
        audio.start()
        applyAudioSettings()
    }

    private fun applyAudioSettings() {
        val s = engine.settings
        audio.configure(s.mute, s.volume, s.musicMute, s.music)
    }

    private fun cancelTouch() {
        resetJoystick()
        stickDragId = -1
        sliderId = -1
        sliderKind = null
        uiId = -1
        uiControl = null
        pressedControl = null
        holdTriggered = false
        holdProgress = 0f
        holdControl = null
    }

    private fun pointerDown(id: Int, x: Float, y: Float, now: Long) {
        downX[id] = x
        downY[id] = y
        val g = engine
        if (gainBanner != null && g.gain != null) {
            uiId = id
            uiControl = "gain.dismiss"
            pressedControl = null
            downAt = now
            return
        }
        if (overlays.isNotEmpty()) {
            val top = overlays[overlays.size - 1]
            if (top is Overlay.StickSetup) {
                val hit = stickSetupHit(x, y)
                if (hit != null) {
                    uiId = id; uiControl = hit; pressedControl = hit; downAt = now
                } else {
                    stickDragId = id
                    moveStickSetup(x, y)
                }
                return
            }
            val hit = overlayControlAt(top, x, y)
            if (hit != null) {
                uiId = id; uiControl = hit; pressedControl = hit; downAt = now
                if (hit == "settings.sfxSlider" || hit == "settings.musicSlider") {
                    sliderId = id; sliderKind = hit
                    updateSlider(x)
                }
            }
            return
        }
        val st = g.state
        if ((st == Screen.LEVELUP || st == Screen.SHOP || st == Screen.RESULT) && now - stateEnteredAt < INPUT_GUARD_MS) return
        val ctrl = hitControl(st, x, y)
        if (ctrl != null) {
            uiId = id; uiControl = ctrl; pressedControl = ctrl; downAt = now
            if (ctrl == "battle.skipShop") {
                holdTriggered = false
                holdProgress = 0f
                holdControl = "battle.skipShop"
            }
            return
        }
        if (st == Screen.PLAYING && x < vw * 0.5f && joyId == -1) {
            startJoystick(id, x, y)
        }
    }

    private fun pointerMove(id: Int, x: Float, y: Float) {
        if (id == joyId) {
            moveJoystick(x, y)
            return
        }
        if (id == stickDragId) {
            moveStickSetup(x, y)
            return
        }
        if (id == sliderId) {
            updateSlider(x)
            return
        }
        if (id == uiId && uiControl != null) {
            downX[id] = x
            downY[id] = y
            val ctrl = uiControl
            val over = if (ctrl == "gain.dismiss") true else controlAt(x, y) == ctrl
            pressedControl = if (over) ctrl else null
        }
    }

    private fun pointerUp(id: Int, x: Float, y: Float, now: Long) {
        downX.remove(id)
        downY.remove(id)
        if (id == joyId) {
            resetJoystick()
            return
        }
        if (id == stickDragId) {
            stickDragId = -1
            return
        }
        if (id == sliderId) {
            sliderId = -1
            sliderKind = null
            saveSettings()
            return
        }
        if (id == uiId) {
            val ctrl = uiControl
            val wasTriggered = holdTriggered
            uiId = -1
            uiControl = null
            pressedControl = null
            holdTriggered = false
            holdProgress = 0f
            holdControl = null
            if (ctrl == null) return
            if (ctrl == "battle.skipShop") {
                if (!wasTriggered && now - downAt >= 60) toast("长按跳过商店")
                return
            }
            if (ctrl == "gain.dismiss") {
                dismissGain()
                return
            }
            val inside: Boolean
            val top = overlays.lastOrNull()
            if (top is Overlay.StickSetup && ctrl.startsWith("stickset.")) {
                inside = stickSetupHit(x, y) == ctrl
            } else if (top != null && ctrl.startsWith(overlayPrefix(top))) {
                inside = overlayControlAt(top, x, y) == ctrl
            } else {
                inside = hitControl(engine.state, x, y) == ctrl
            }
            if (inside) click(ctrl)
        }
    }

    private fun overlayPrefix(ov: Overlay): String = when (ov) {
        is Overlay.Settings -> "settings."
        is Overlay.Stats -> "stats."
        is Overlay.WeaponSheet -> "weapon."
        is Overlay.Confirm -> "confirm."
        is Overlay.StickSetup -> "stickset."
    }

    private fun controlAt(x: Float, y: Float): String? {
        if (overlays.isNotEmpty()) {
            val top = overlays[overlays.size - 1]
            return if (top is Overlay.StickSetup) stickSetupHit(x, y) else overlayControlAt(top, x, y)
        }
        return hitControl(engine.state, x, y)
    }

    // ---- joystick ----
    private fun startJoystick(id: Int, x: Float, y: Float) {
        joyId = id
        joyActive = true
        if (engine.settings.stick == "fixed") {
            joyBaseX = L.stickBaseX(engine.settings)
            joyBaseY = L.stickBaseY(engine.settings)
        } else {
            joyBaseX = x
            joyBaseY = y
            clampBase()
        }
        applyJoystick(x, y, follow = engine.settings.stick != "fixed")
    }

    private fun moveJoystick(x: Float, y: Float) {
        applyJoystick(x, y, follow = engine.settings.stick != "fixed")
    }

    private fun applyJoystick(x: Float, y: Float, follow: Boolean) {
        var dx = x - joyBaseX
        var dy = y - joyBaseY
        var len = hypot(dx, dy)
        if (follow && len > STICK_TRAVEL) {
            val ex = len - STICK_TRAVEL
            joyBaseX += dx / len * ex
            joyBaseY += dy / len * ex
            clampBase()
            dx = x - joyBaseX
            dy = y - joyBaseY
            len = hypot(dx, dy)
        }
        if (len < 0.001f) {
            joyKnobX = 0f; joyKnobY = 0f
            engine.moveX = 0.0; engine.moveY = 0.0
            return
        }
        val ux = dx / len
        val uy = dy / len
        val kOff = min(len, STICK_TRAVEL)
        joyKnobX = ux * kOff
        joyKnobY = uy * kOff
        val mag = ((len - STICK_DEAD) / (STICK_TRAVEL - STICK_DEAD)).coerceIn(0f, 1f)
        engine.moveX = (ux * mag).toDouble()
        engine.moveY = (uy * mag).toDouble()
    }

    private fun clampBase() {
        joyBaseX = joyBaseX.coerceIn(52f, vw - 52f)
        joyBaseY = joyBaseY.coerceIn(52f, 338f)
    }

    private fun resetJoystick() {
        joyId = -1
        joyActive = false
        joyKnobX = 0f
        joyKnobY = 0f
        engine.moveX = 0.0
        engine.moveY = 0.0
    }

    // ---- slider / stick setup ----
    private fun updateSlider(x: Float) {
        val kind = sliderKind ?: return
        val box = if (kind == "settings.sfxSlider") L.sfxTrack() else L.musicTrack()
        val x0 = box.x + 8f
        val x1 = box.right - 8f
        val v = ((x - x0) / (x1 - x0)).coerceIn(0f, 1f).toDouble()
        val s = engine.settings
        if (kind == "settings.sfxSlider") s.volume = v else s.music = v
        applyAudioSettings()
    }

    private fun moveStickSetup(x: Float, y: Float) {
        stickSetupX = x.coerceIn(60f, vw - 60f)
        stickSetupY = y.coerceIn(60f, 330f)
    }

    // ---- hit testing ----
    private fun stickSetupHit(x: Float, y: Float): String? = when {
        L.stickCancelBtn.contains(x, y) -> "stickset.cancel"
        L.stickDefaultBtn.contains(x, y) -> "stickset.default"
        L.stickSaveBtn.contains(x, y) -> "stickset.save"
        else -> null
    }

    private fun overlayControlAt(ov: Overlay, x: Float, y: Float): String? {
        when (ov) {
            is Overlay.Settings -> {
                if (L.settingsDoneBtn.contains(x, y)) return "settings.done"
                if (L.sfxMuteBtn().contains(x, y)) return "settings.muteSfx"
                if (L.musicMuteBtn().contains(x, y)) return "settings.muteMusic"
                if (L.sfxTrack().contains(x, y)) return "settings.sfxSlider"
                if (L.musicTrack().contains(x, y)) return "settings.musicSlider"
                for (i in 0 until 3) if (L.fxBtn(i).contains(x, y)) return "settings.fx.$i"
                if (L.shakeBtn().contains(x, y)) return "settings.shake"
                if (L.vibBtn().contains(x, y)) return "settings.vib"
                if (L.stickFloatBtn().contains(x, y)) return "settings.stick.float"
                if (L.stickFixedBtn().contains(x, y)) return "settings.stick.fixed"
                if (L.placeStickBtn().contains(x, y)) return "settings.placeStick"
                if (L.quitRunBtn().contains(x, y)) return "settings.quitRun"
                return null
            }
            is Overlay.Stats -> {
                if (L.statsCloseBtn.contains(x, y)) return "stats.close"
                return null
            }
            is Overlay.WeaponSheet -> {
                if (L.weaponMergeBtn.contains(x, y)) return "weapon.merge"
                if (L.weaponRecycleBtn.contains(x, y)) return "weapon.recycle"
                if (L.weaponCloseBtn.contains(x, y)) return "weapon.close"
                return null
            }
            is Overlay.Confirm -> {
                if (L.confirmOkBtn.contains(x, y)) return "confirm.ok"
                if (L.confirmCancelBtn.contains(x, y)) return "confirm.cancel"
                return null
            }
            is Overlay.StickSetup -> return stickSetupHit(x, y)
        }
    }

    private fun shopBuyBox(i: Int): Box {
        val c = L.shopCard(i)
        return Box(c.x + 10f, c.bottom - 10f - 44f, c.w - 20f - 6f - 44f, 44f)
    }

    private fun shopLockBox(i: Int): Box {
        val c = L.shopCard(i)
        return Box(c.right - 10f - 44f, c.bottom - 10f - 44f, 44f, 44f)
    }

    private fun hitControl(st: Screen, x: Float, y: Float): String? {
        when (st) {
            Screen.MENU -> return when {
                L.startBtn.contains(x, y) -> "menu.start"
                L.menuSettingsBtn.contains(x, y) -> "menu.settings"
                else -> null
            }
            Screen.SELECT -> {
                if (L.backBtn.contains(x, y)) return "select.back"
                for (i in 0..5) if (L.heroCard(i).contains(x, y)) return "select.hero.$i"
                for (i in 0..2) if (L.diffBtn(i).contains(x, y)) return "select.diff.$i"
                if (L.sortieBtn.contains(x, y)) return "select.sortie"
                return null
            }
            Screen.PLAYING -> return when {
                L.pauseBtn.contains(x, y) -> "battle.pause"
                L.skipLvBtn.contains(x, y) -> "battle.skipLv"
                L.skipShopBtn.contains(x, y) -> "battle.skipShop"
                else -> null
            }
            Screen.LEVELUP -> {
                if (L.levelSettingsBtn.contains(x, y)) return "levelup.settings"
                for (i in engine.upgradeChoices.indices) if (L.levelCard(i).contains(x, y)) return "levelup.card.$i"
                return null
            }
            Screen.SHOP -> {
                if (L.shopSettingsBtn.contains(x, y)) return "shop.settings"
                if (L.shopStatsBtn.contains(x, y)) return "shop.stats"
                for (i in 0..3) {
                    val c = L.shopCard(i)
                    if (!c.contains(x, y)) continue
                    val o = engine.shop?.offers?.getOrNull(i) ?: return null
                    if (o.sold) return null
                    if (shopBuyBox(i).contains(x, y)) return "shop.buy.$i"
                    if (shopLockBox(i).contains(x, y)) return "shop.lock.$i"
                    return null
                }
                val order = engine.weaponOrder()
                for (i in 0..5) {
                    if (i < order.size && L.shopSlot(i).contains(x, y)) return "shop.slot.$i"
                }
                if (L.rerollBtn.contains(x, y)) return "shop.reroll"
                if (L.nextBtn.contains(x, y)) return "shop.next"
                return null
            }
            Screen.PAUSED -> return when {
                L.continueBtn.contains(x, y) -> "pause.resume"
                L.pauseSettingsBtn.contains(x, y) -> "pause.settings"
                L.pauseQuitBtn.contains(x, y) -> "pause.quit"
                else -> null
            }
            Screen.RESULT -> {
                if (engine.resultEndlessAvailable) {
                    if (L.endlessBtn.contains(x, y)) return "result.endless"
                    if (L.retryBtnWin.contains(x, y)) return "result.retry"
                    if (L.menuBtnWin.contains(x, y)) return "result.menu"
                } else {
                    if (L.retryBtnLose.contains(x, y)) return "result.retry"
                    if (L.menuBtnLose.contains(x, y)) return "result.menu"
                }
                return null
            }
        }
        return null
    }

    // ---- clicks ----
    private fun clickTone() {
        audio.tone(480.0, 0.04, "sine", 0.05, 0.0, "click")
    }

    private fun openOverlay(ov: Overlay) {
        overlays.add(ov)
    }

    private fun closeOverlay() {
        if (overlays.isNotEmpty()) overlays.removeAt(overlays.size - 1)
    }

    private fun dismissGain() {
        gainBanner = null
        if (engine.gain != null) engine.afterGain()
    }

    private fun weaponIndex(w: Weapon): Int {
        val p = engine.p ?: return -1
        for (i in p.weapons.indices) if (p.weapons[i] === w) return i
        return -1
    }

    private fun click(ctrl: String) {
        val g = engine
        val s = g.settings
        val roman = com.starfall.survivor.core.ROMAN
        when {
            ctrl == "menu.start" -> { clickTone(); g.showSelect() }
            ctrl == "menu.settings" -> { clickTone(); openOverlay(Overlay.Settings) }
            ctrl == "select.back" -> { clickTone(); g.showMenu() }
            ctrl.startsWith("select.hero.") -> {
                g.selectedHero = ctrl.substringAfterLast('.').toInt().coerceIn(0, Data.HEROES.size - 1)
                clickTone(); saveSettings()
            }
            ctrl.startsWith("select.diff.") -> {
                g.selectedDiff = ctrl.substringAfterLast('.').toInt().coerceIn(0, Data.DIFFICULTIES.size - 1)
                clickTone(); saveSettings()
            }
            ctrl == "select.sortie" -> { clickTone(); g.startRun(g.selectedHero, g.selectedDiff) }
            ctrl == "battle.pause" -> g.pauseGame()
            ctrl == "battle.skipLv" -> g.toggleSkipLevelUp()
            ctrl == "levelup.settings" -> { clickTone(); openOverlay(Overlay.Settings) }
            ctrl.startsWith("levelup.card.") -> {
                val i = ctrl.substringAfterLast('.').toInt()
                g.chooseUpgrade(i)
                val gain = g.gain
                if (gain != null) {
                    gainBanner = gain
                    gainShownAt = SystemClock.uptimeMillis()
                    if (g.p != null && g.p!!.pendingLevels > 0) {
                        // roll the next choices right away so the banner never blocks the next pick
                        g.afterGain()
                    }
                }
            }
            ctrl == "shop.settings" -> { clickTone(); openOverlay(Overlay.Settings) }
            ctrl == "shop.stats" -> { clickTone(); openOverlay(Overlay.Stats) }
            ctrl.startsWith("shop.buy.") -> {
                val i = ctrl.substringAfterLast('.').toInt()
                if (!g.buyOffer(i)) {
                    shakeOffer = i
                    shakeAt = SystemClock.uptimeMillis()
                }
            }
            ctrl.startsWith("shop.lock.") -> g.toggleLock(ctrl.substringAfterLast('.').toInt())
            ctrl.startsWith("shop.slot.") -> {
                val i = ctrl.substringAfterLast('.').toInt()
                val order = g.weaponOrder()
                val p = g.p
                if (p != null && i in order.indices) {
                    clickTone()
                    openOverlay(Overlay.WeaponSheet(p.weapons[order[i]]))
                }
            }
            ctrl == "shop.reroll" -> {
                if (!g.rerollShop()) shakeRerollAt = SystemClock.uptimeMillis()
            }
            ctrl == "shop.next" -> g.nextWave()
            ctrl == "pause.resume" -> g.resumeGame()
            ctrl == "pause.settings" -> { clickTone(); openOverlay(Overlay.Settings) }
            ctrl == "pause.quit" -> {
                clickTone()
                openOverlay(Overlay.Confirm("quit", "退出本局？", "本局进度会清空并回到主菜单。", "退出本局"))
            }
            ctrl == "result.menu" -> { clickTone(); overlays.clear(); g.showMenu() }
            ctrl == "result.retry" -> {
                clickTone()
                val p = g.p
                val run = g.run
                if (p != null && run != null) {
                    val hi = Data.HEROES.indexOfFirst { it.id == p.heroId }.coerceAtLeast(0)
                    overlays.clear()
                    g.startRun(hi, run.difficulty)
                }
            }
            ctrl == "result.endless" -> { clickTone(); g.continueEndless() }
            ctrl == "settings.done" -> { clickTone(); closeOverlay() }
            ctrl == "settings.muteSfx" -> { s.mute = !s.mute; applyAudioSettings(); saveSettings(); clickTone() }
            ctrl == "settings.muteMusic" -> { s.musicMute = !s.musicMute; applyAudioSettings(); saveSettings(); clickTone() }
            ctrl.startsWith("settings.fx.") -> {
                val i = ctrl.substringAfterLast('.').toInt().coerceIn(0, 2)
                s.fx = listOf("high", "mid", "low")[i]
                g.applyFx()
                saveSettings(); clickTone()
            }
            ctrl == "settings.shake" -> { s.shake = !s.shake; if (!s.shake) g.shake = 0.0; saveSettings(); clickTone() }
            ctrl == "settings.vib" -> {
                s.vibration = !s.vibration
                if (s.vibration) vibrate(20)
                saveSettings(); clickTone()
            }
            ctrl == "settings.stick.float" -> { s.stick = "float"; saveSettings(); clickTone() }
            ctrl == "settings.stick.fixed" -> {
                s.stick = "fixed"
                if (s.stickX < 0) { s.stickX = 80.0 / vw; s.stickY = 312.0 / 390.0 }
                saveSettings(); clickTone()
            }
            ctrl == "settings.placeStick" -> {
                if (s.stick != "fixed") {
                    toast("请先选择固定位置")
                } else {
                    clickTone()
                    stickSetupX = L.stickBaseX(s)
                    stickSetupY = L.stickBaseY(s)
                    openOverlay(Overlay.StickSetup)
                }
            }
            ctrl == "settings.quitRun" -> {
                if (g.run != null && g.state != Screen.MENU) {
                    clickTone()
                    openOverlay(Overlay.Confirm("quit", "退出本局？", "本局进度会清空并回到主菜单。", "退出本局"))
                } else toast("当前没有进行中的对局")
            }
            ctrl == "stats.close" -> { clickTone(); closeOverlay() }
            ctrl == "weapon.merge" -> {
                val ov = overlays.lastOrNull() as? Overlay.WeaponSheet ?: return
                val w = ov.weapon
                val def = Data.weapon(w.id)
                val cur = roman[w.tier.coerceIn(0, 3)]
                val nxt = roman[(w.tier + 1).coerceAtMost(3)]
                clickTone()
                openOverlay(Overlay.Confirm("merge", "合成武器？", "两把${def.name} $cur 合为一把 $nxt 阶。", "合成", w))
            }
            ctrl == "weapon.recycle" -> {
                val ov = overlays.lastOrNull() as? Overlay.WeaponSheet ?: return
                val w = ov.weapon
                val def = Data.weapon(w.id)
                val cur = roman[w.tier.coerceIn(0, 3)]
                clickTone()
                openOverlay(Overlay.Confirm("recycle", "回收${def.name} $cur？", "得到 ${g.recycleValue(w)} 星屑，回收后无法撤销。", "回收", w))
            }
            ctrl == "weapon.close" -> { clickTone(); closeOverlay() }
            ctrl == "confirm.cancel" -> { clickTone(); closeOverlay() }
            ctrl == "confirm.ok" -> confirmOk()
            ctrl == "stickset.cancel" -> { clickTone(); closeOverlay() }
            ctrl == "stickset.default" -> { stickSetupX = 80f; stickSetupY = 312f; clickTone() }
            ctrl == "stickset.save" -> {
                s.stick = "fixed"
                s.stickX = (stickSetupX / vw).toDouble()
                s.stickY = (stickSetupY / 390f).toDouble()
                saveSettings()
                clickTone()
                closeOverlay()
                toast("已保存摇杆位置")
            }
        }
    }

    private fun confirmOk() {
        val top = overlays.lastOrNull() as? Overlay.Confirm ?: return
        when (top.kind) {
            "merge" -> {
                val w = top.weapon
                overlays.clear()
                if (w != null) engine.mergeWeapon(weaponIndex(w))
            }
            "recycle" -> {
                val w = top.weapon
                overlays.clear()
                if (w != null) engine.recycleWeapon(weaponIndex(w))
            }
            "quit" -> {
                overlays.clear()
                engine.showMenu()
            }
        }
    }

    companion object {
        const val STEP = 1.0 / 60.0
        const val HOLD_MS = 600L
        const val INPUT_GUARD_MS = 400L
        const val GAIN_BANNER_MS = 1800L
        const val STICK_RADIUS = 52f
        const val STICK_TRAVEL = 40f
        const val STICK_DEAD = 6f
    }
}
