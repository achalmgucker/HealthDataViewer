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
                val firstDayOfWeek = currentFirstDayOfWeek()
                // Re-check permissions and data whenever the user returns to the app, since they
                // may have changed them in the Health Connect settings in the meantime. The week
                // start is passed first, so every load uses the one of the current app language.
                LifecycleResumeEffect(firstDayOfWeek) {
                    viewModel.setFirstDayOfWeek(firstDayOfWeek)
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

    /** Opens Health Connect in the Play Store (Android 13: install or update). */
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

    /** Opens the Health Connect settings, e.g. to change permanently denied permissions. */
    private fun openHealthConnect() {
        try {
            startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            openPlayStore()
        }
    }
}
