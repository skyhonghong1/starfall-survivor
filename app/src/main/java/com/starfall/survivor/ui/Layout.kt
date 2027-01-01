package com.starfall.survivor.ui

import com.starfall.survivor.core.Settings
import kotlin.math.max
import kotlin.math.min

/** All UI rectangles in virtual design units (screen height = 390, width = vw >= ~693). */
class Layout(val vw: Float) {
    val h = 390f
    val overlayMode: Boolean
    val s: Float
    val field: Box

    init {
        val cand = min(h / 900f, (vw - 144f) / 1600f)
        if (cand < 0.36f) {
            overlayMode = true
            s = max(vw / 1600f, h / 900f)
        } else {
            overlayMode = false
            s = cand
        }
        field = Box((vw - 1600f * s) / 2f, (h - 900f * s) / 2f, 1600f * s, 900f * s)
    }

    fun worldX(x: Double): Float = field.x + x.toFloat() * s
    fun worldY(y: Double): Float = field.y + y.toFloat() * s

    // ---- menu ----
    val startBtn = Box(64f, 250f, 168f, 56f)
    val menuSettingsBtn = Box(240f, 250f, 104f, 56f)

    // ---- select ----
    val backBtn = Box(24f, 16f, 72f, 36f)
    fun heroCard(i: Int) = Box(24f + (i % 3) * 150f, 68f + (i / 3) * 155f, 140f, 145f)
    val selPanel = Box(484f, 16f, vw - 504f, 358f)
    private val diffW = (vw - 36f - 500f - 8f) / 3f
    fun diffBtn(i: Int) = Box(500f + i * (diffW + 4f), 172f, diffW, 44f)
    val sortieBtn = Box(500f, 302f, vw - 36f - 500f, 56f)

    // ---- battle ----
    val pauseBtn = Box(vw - 64f, 8f, 52f, 48f)
    val skipLvBtn = Box(vw - 71f, 280f, 66f, 48f)
    val skipShopBtn = Box(vw - 71f, 334f, 66f, 48f)
    fun weaponSlot(i: Int) = Box(vw - 73f + (i % 2) * 38f, 138f + (i / 2) * 38f, 34f, 34f)
    val bossBar = Box(vw / 2f - 200f, 8f, 400f, 24f)

    fun stickBaseX(settings: Settings): Float =
        if (settings.stickX >= 0) (settings.stickX * vw).toFloat() else 80f
    fun stickBaseY(settings: Settings): Float =
        if (settings.stickY >= 0) (settings.stickY * 390.0).toFloat() else 312f

    // ---- level up ----
    val statsPanel = Box(16f, 16f, 152f, 358f)
    val levelSettingsBtn = Box(vw - 56f, 16f, 40f, 36f)
    private val cardW = (vw - 16f - 188f - 20f) / 3f
    fun levelCard(i: Int) = Box(188f + i * (cardW + 10f), 80f, cardW, 294f)

    // ---- shop ----
    val shopSettingsBtn = Box(vw - 56f, 14f, 40f, 36f)
    val shopStatsBtn = Box(vw - 120f, 14f, 56f, 36f)
    val shopCoinsRight = vw - 136f
    private val shopCardW = (vw - 32f - 24f) / 4f
    fun shopCard(i: Int) = Box(16f + i * (shopCardW + 8f), 60f, shopCardW, 224f)
    fun shopSlot(i: Int) = Box(20f + i * 53f, 320f, 48f, 48f)
    val nextBtn = Box(vw - 216f, 320f, 200f, 48f)
    val rerollBtn = Box(vw - 216f - 8f - 112f, 320f, 112f, 48f)

    // ---- pause ----
    val continueBtn = Box(64f, 168f, 220f, 48f)
    val pauseSettingsBtn = Box(64f, 224f, 220f, 48f)
    val pauseQuitBtn = Box(64f, 280f, 220f, 48f)
    val pausePanel = Box(vw - 40f - 380f, 32f, 380f, 326f)

    // ---- result ----
    val resultStatsX = vw - 40f - 440f
    val resultStatW = 212f
    val resultStatH = 64f
    fun resultCell(i: Int) = Box(resultStatsX + (i % 2) * (resultStatW + 16f), 28f + (i / 2) * (resultStatH + 8f), resultStatW, resultStatH)
    val endlessBtn = Box(vw - 40f - 180f, 318f, 180f, 48f)
    val retryBtnWin = Box(endlessBtn.x - 8f - 120f, 318f, 120f, 48f)
    val menuBtnWin = Box(retryBtnWin.x - 8f - 128f, 318f, 128f, 48f)
    val retryBtnLose = Box(vw - 40f - 200f, 318f, 200f, 48f)
    val menuBtnLose = Box(retryBtnLose.x - 8f - 128f, 318f, 128f, 48f)

    // ---- settings sheet ----
    val settingsSheet = Box((vw - 620f) / 2f, 20f, 620f, 350f)
    val settingsDoneBtn = Box(settingsSheet.right - 18f - 72f, settingsSheet.y + 18f, 72f, 36f)
    val setLX = settingsSheet.x + 22f
    val setRX = settingsSheet.x + 22f + 300f
    val setRowY0 = settingsSheet.y + 56f
    fun setRow(y0: Float, i: Int) = y0 + i * 48f
    fun sfxTrack(): Box = Box(setLX + 56f, setRowY0 + 10f, 130f, 28f)
    fun sfxMuteBtn(): Box = Box(setLX + 56f + 130f + 12f, setRowY0 + 6f, 64f, 36f)
    fun musicTrack(): Box = Box(setLX + 56f, setRowY0 + 48f + 10f, 130f, 28f)
    fun musicMuteBtn(): Box = Box(setLX + 56f + 130f + 12f, setRowY0 + 48f + 6f, 64f, 36f)
    fun fxBtn(i: Int): Box = Box(setLX + 56f + i * 44f, setRowY0 + 96f + 6f, 40f, 36f)
    fun shakeBtn(): Box = Box(setLX + 56f, setRowY0 + 144f + 6f, 64f, 36f)
    fun vibBtn(): Box = Box(setLX + 56f, setRowY0 + 192f + 6f, 64f, 36f)
    fun stickFloatBtn(): Box = Box(setRX + 44f, setRowY0 + 6f, 86f, 36f)
    fun stickFixedBtn(): Box = Box(setRX + 44f + 90f, setRowY0 + 6f, 76f, 36f)
    fun placeStickBtn(): Box = Box(setRX + 44f, setRowY0 + 48f + 6f, 128f, 36f)
    fun quitRunBtn(): Box = Box(setRX + 44f, settingsSheet.y + 276f, 232f, 40f)

    // ---- stats sheet ----
    val statsSheet = Box((vw - 480f) / 2f, 40f, 480f, 310f)
    val statsCloseBtn = Box(statsSheet.right - 18f - 56f, statsSheet.y + 16f, 56f, 32f)

    // ---- weapon sheet ----
    val weaponSheet = Box((vw - 380f) / 2f, 64f, 380f, 252f)
    val weaponCloseBtn = Box(weaponSheet.x + 18f, weaponSheet.y + 202f, 344f, 32f)
    val weaponMergeBtn = Box(weaponSheet.x + 18f, weaponSheet.y + 152f, 166f, 44f)
    val weaponRecycleBtn = Box(weaponSheet.x + 196f, weaponSheet.y + 152f, 166f, 44f)

    // ---- confirm sheet ----
    val confirmSheet = Box((vw - 340f) / 2f, 107f, 340f, 176f)
    val confirmOkBtn = Box(confirmSheet.right - 18f - 88f, confirmSheet.bottom - 18f - 36f, 88f, 36f)
    val confirmCancelBtn = Box(confirmOkBtn.x - 8f - 72f, confirmOkBtn.y, 72f, 36f)

    // ---- stick setup ----
    val stickSaveBtn = Box(vw - 24f - 96f, 318f, 96f, 48f)
    val stickDefaultBtn = Box(stickSaveBtn.x - 8f - 96f, 318f, 96f, 48f)
    val stickCancelBtn = Box(stickDefaultBtn.x - 8f - 72f, 318f, 72f, 48f)
}
