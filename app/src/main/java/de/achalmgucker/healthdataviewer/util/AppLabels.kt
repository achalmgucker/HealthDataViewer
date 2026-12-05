package de.achalmgucker.healthdataviewer.util

import android.content.pm.PackageManager
import java.util.concurrent.ConcurrentHashMap

/**
 * Anzeigenamen installierter Apps, z. B. „OHealth“ statt „com.heytap.health.international“.
 *
 * Seit Android 11 sind andere Apps nur sichtbar, wenn sie im Manifest unter `<queries>` erfasst
 * sind. Ist eine App nicht sichtbar oder nicht installiert, wird der Paketname zurückgegeben.
 */
object AppLabels {

    private val cache = ConcurrentHashMap<String, String>()

    fun label(packageManager: PackageManager, packageName: String): String =
        cache.getOrPut(packageName) {
            try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
            } catch (_: PackageManager.NameNotFoundException) {
                packageName
            }
        }
}
