package de.achalmgucker.healthdataviewer.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.achalmgucker.healthdataviewer.data.HealthConnectRepository
import de.achalmgucker.healthdataviewer.ui.theme.HealthDataViewerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HealthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HealthDataViewerTheme {
                // Bei jeder Rückkehr in die App Berechtigungen und Daten neu prüfen, da der Nutzer
                // sie zwischenzeitlich in den Health-Connect-Einstellungen geändert haben kann.
                LifecycleResumeEffect(Unit) {
                    viewModel.refresh()
                    onPauseOrDispose { }
                }
                HealthDataScreen(
                    viewModel = viewModel,
                    onOpenPlayStore = ::openPlayStore,
                    onOpenHealthConnect = ::openHealthConnect,
                    onShowPrivacy = { startActivity(Intent(this, PermissionsRationaleActivity::class.java)) },
                )
            }
        }
    }

    /** Öffnet Health Connect im Play Store (Android 13: Installation oder Update). */
    private fun openPlayStore() {
        val uri = "market://details?id=${HealthConnectRepository.PROVIDER_PACKAGE}&url=healthconnect%3A%2F%2Fonboarding".toUri()
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.android.vending")
            putExtra("overlay", true)
            putExtra("callerId", packageName)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    "https://play.google.com/store/apps/details?id=${HealthConnectRepository.PROVIDER_PACKAGE}".toUri(),
                )
            )
        }
    }

    /** Öffnet die Health-Connect-Einstellungen, z. B. um dauerhaft verweigerte Berechtigungen zu ändern. */
    private fun openHealthConnect() {
        try {
            startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            openPlayStore()
        }
    }
}
