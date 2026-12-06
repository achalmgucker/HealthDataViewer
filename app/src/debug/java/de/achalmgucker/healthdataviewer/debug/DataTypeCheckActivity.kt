package de.achalmgucker.healthdataviewer.debug

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import de.achalmgucker.healthdataviewer.ui.theme.HealthDataViewerTheme
import de.achalmgucker.healthdataviewer.util.AppLabels
import de.achalmgucker.healthdataviewer.util.Formatters
import kotlinx.coroutines.launch

/**
 * Nur in der Debug-Version: prüft für alle Health-Connect-Datentypen, ob auf diesem Gerät Daten
 * vorliegen, von welchen Apps und Geräten sie stammen und welche Unterstrukturen sie enthalten.
 * Das Ergebnis steht auf dem Bildschirm und zusätzlich im Logcat (Tag [TAG]).
 */
class DataTypeCheckActivity : ComponentActivity() {

    private val client by lazy { HealthConnectClient.getOrCreate(this) }
    private val check by lazy { DataTypeCheck(client) }

    private val results = mutableStateOf<List<TypeResult>>(emptyList())
    private val running = mutableStateOf(false)
    private val missingPermissions = mutableIntStateOf(0)

    private lateinit var requestPermissions: ActivityResultLauncher<Set<String>>

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestPermissions = registerForActivityResult(
            PermissionController.createRequestPermissionResultContract()
        ) { runCheck() }

        setContent {
            HealthDataViewerTheme {
                Scaffold(topBar = { TopAppBar(title = { Text("Datentypen in Health Connect") }) }) { padding ->
                    CheckScreen(
                        results = results.value,
                        running = running.value,
                        missingPermissions = missingPermissions.intValue,
                        onRequestPermissions = { requestPermissions.launch(check.permissions()) },
                        onRun = ::runCheck,
                        contentPadding = padding,
                    )
                }
            }
        }
        runCheck()
    }

    private fun runCheck() {
        if (running.value) return
        running.value = true
        lifecycleScope.launch {
            try {
                val granted = client.permissionController.getGrantedPermissions()
                missingPermissions.intValue = (check.permissions() - granted).size
                val list = mutableListOf<TypeResult>()
                DataTypeCatalog.all.forEach { type ->
                    val result = check.check(type, granted)
                    list += result
                    results.value = list.toList()
                    Log.i(TAG, logLine(result))
                }
            } finally {
                running.value = false
            }
        }
    }

    private fun logLine(result: TypeResult): String {
        val name = "${result.dataType.group.name}/${result.dataType.name}"
        return when (val s = result.status) {
            TypeStatus.Unsupported -> "$name: nicht unterstützt"
            TypeStatus.NoPermission -> "$name: keine Berechtigung"
            is TypeStatus.Failed -> "$name: Fehler ${s.message}"
            is TypeStatus.Found -> if (s.count == 0) "$name: 0" else
                "$name: ${s.count}${if (s.capped) "+" else ""} [${s.first} … ${s.last}] " +
                    "Quellen=${s.sources} Geräte=${s.devices} ${s.details}"
        }
    }

    companion object {
        const val TAG = "HDV_TYPES"
    }
}

@Composable
private fun CheckScreen(
    results: List<TypeResult>,
    running: Boolean,
    missingPermissions: Int,
    onRequestPermissions: () -> Unit,
    onRun: () -> Unit,
    contentPadding: PaddingValues,
) {
    val withData = results.filter { (it.status as? TypeStatus.Found)?.count?.let { n -> n > 0 } == true }
    val without = results - withData.toSet()
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Zeitraum: ältester bis neuester Eintrag. Anzahl, Quellen und Details: die neuesten " +
                        "höchstens 5000 Einträge je Typ. Es wird nichts geschrieben.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (missingPermissions > 0) {
                    Text(
                        "Für $missingPermissions Datentypen fehlt die Leseberechtigung.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRequestPermissions, enabled = !running) { Text("Berechtigungen") }
                    OutlinedButton(onClick = onRun, enabled = !running) { Text("Erneut prüfen") }
                }
                if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        if (withData.isNotEmpty()) {
            item { SectionTitle("Mit Daten (${withData.size})") }
            items(withData, key = { it.dataType.name }) { FoundCard(it) }
        }
        if (without.isNotEmpty()) {
            item { SectionTitle("Ohne Daten (${without.size})") }
            items(without, key = { "none-" + it.dataType.name }) { result ->
                Text(
                    "${result.dataType.name} · ${result.dataType.group.label} · ${statusText(result.status)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}

private fun statusText(status: TypeStatus): String = when (status) {
    TypeStatus.Unsupported -> "von Health Connect nicht unterstützt"
    TypeStatus.NoPermission -> "keine Berechtigung"
    is TypeStatus.Failed -> "Fehler: ${status.message}"
    is TypeStatus.Found -> "keine Einträge"
}

@Composable
private fun FoundCard(result: TypeResult) {
    val found = result.status as TypeStatus.Found
    val packageManager = LocalContext.current.packageManager
    val highlight = result.dataType.group != TypeGroup.USED
    Card(
        colors = if (highlight) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        else CardDefaults.cardColors(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${result.dataType.name} · ${result.dataType.group.label}", style = MaterialTheme.typography.titleSmall)
            Text(
                "${found.count}${if (found.capped) "+" else ""} Einträge" +
                    (if (found.first != null && found.last != null)
                        ", ${Formatters.dayMonth(found.first)} ${found.first.year} – " +
                            "${Formatters.dayMonth(found.last)} ${found.last.year}" else ""),
                style = MaterialTheme.typography.bodyMedium,
            )
            found.sources.entries.sortedByDescending { it.value }.forEach { (pkg, n) ->
                Text(
                    "Quelle: ${AppLabels.label(packageManager, pkg)} ($n)",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (found.devices.isNotEmpty()) {
                Text("Geräte: ${found.devices.joinToString()}", style = MaterialTheme.typography.bodySmall)
            }
            found.details.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
