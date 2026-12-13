package com.hoangbinhan.screenwrecker.settings

import android.content.Context
import androidx.core.content.edit
import com.hoangbinhan.screenwrecker.core.WeaponId

/** Persisted user choices (spec 001 data model: Settings). */
class WreckPrefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("wreck_prefs", Context.MODE_PRIVATE)

    var soundOn: Boolean
        get() = sp.getBoolean(KEY_SOUND, true)
        set(v) = sp.edit { putBoolean(KEY_SOUND, v) }

    var vibrationOn: Boolean
        get() = sp.getBoolean(KEY_VIBRATION, true)
        set(v) = sp.edit { putBoolean(KEY_VIBRATION, v) }

    var barOnTop: Boolean
        get() = sp.getBoolean(KEY_BAR_TOP, false)
        set(v) = sp.edit { putBoolean(KEY_BAR_TOP, v) }

    var selectedWeapon: WeaponId
        get() = WeaponId.fromName(sp.getString(KEY_WEAPON, null))
        set(v) = sp.edit { putString(KEY_WEAPON, v.name) }

    val totalHits: Long
        get() = sp.getLong(KEY_HITS, 0L)

    fun addHits(n: Long) {
        if (n <= 0) return
        sp.edit { putLong(KEY_HITS, totalHits + n) }
    }

    private companion object {
        const val KEY_SOUND = "sound_on"
        const val KEY_VIBRATION = "vibration_on"
        const val KEY_BAR_TOP = "bar_on_top"
        const val KEY_WEAPON = "selected_weapon"
        const val KEY_HITS = "total_hits"
    }
}
