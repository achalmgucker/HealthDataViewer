package de.achalmgucker.healthdataviewer.util

import android.content.pm.PackageManager
import java.util.concurrent.ConcurrentHashMap

/**
 * Display names of installed apps, e.g. "OHealth" instead of "com.heytap.health.international".
 *
 * Since Android 11 other apps are only visible if they are covered by `<queries>` in the
 * manifest. If an app is not visible or not installed, the package name is returned.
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
