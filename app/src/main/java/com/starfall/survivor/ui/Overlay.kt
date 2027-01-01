package com.starfall.survivor.ui

import com.starfall.survivor.core.Weapon

sealed class Overlay {
    object Settings : Overlay()
    object Stats : Overlay()
    object StickSetup : Overlay()
    data class WeaponSheet(val weapon: Weapon) : Overlay()
    data class Confirm(
        val kind: String,
        val title: String,
        val message: String,
        val okLabel: String,
        val weapon: Weapon? = null
    ) : Overlay()
}

class ToastMsg(val text: String, val bad: Boolean, val at: Long)
