package de.achalmgucker.healthdataviewer.data

import android.content.Context
import androidx.core.content.edit

/**
 * App settings, stored only on this device (no backup, see manifest).
 * Currently only the user-entered maximum heart rate for the heart rate zones.
 */
class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun maxHeartRate(): Int? = prefs.getInt(KEY_MAX_HEART_RATE, 0).takeIf { it > 0 }

    fun setMaxHeartRate(value: Int?) = prefs.edit {
        if (value == null) remove(KEY_MAX_HEART_RATE) else putInt(KEY_MAX_HEART_RATE, value)
    }

    private companion object {
        const val KEY_MAX_HEART_RATE = "max_heart_rate"
    }
}
