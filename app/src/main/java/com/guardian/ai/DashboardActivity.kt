package com.guardian.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DashboardActivity : ComponentActivity() {
    private var revision by mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        revision++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var health by remember { mutableStateOf("Reading device...") }
                var baseline by remember { mutableStateOf("Loading local history...") }
                var maintenance by remember { mutableStateOf("") }
                var historyEnabled by remember { mutableStateOf(false) }
                var category by remember { mutableStateOf("storage_review") }
                var outcome by remember { mutableStateOf("outcome_unknown") }
                var pending by remember { mutableStateOf<Pair<String, String>?>(null) }
                var status by remember { mutableStateOf("") }
                val app = applicationContext
                LaunchedEffect(revision) {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val generation = HealthHistory.generation(app)
                            val h = DeviceMonitor.read(app)
                            HealthHistory.record(app, h, generation)
                            val power = when (h.powerConnected) {
                                0 -> "Unplugged"
                                1 -> "Connected to power"
                                else -> "Power connection unknown"
                            }
                            listOf(GuardianBrain().summary(DisplayCapacity.read(app, h)) + "\n" + power + "\nMeasured: " +
                                DateFormat.getDateTimeInstance().format(Date(h.timestamp)),
                                HealthHistory.report(app) + "\n\n" + HealthHistory.baseline(app, h),
                                HealthHistory.maintenanceReport(app), HealthHistory.enabled(app).toString())
                        }.getOrElse { listOf("Device report unavailable.", "History unavailable.", "", "false") }
                    }
                    health = result[0]; baseline = result[1]; maintenance = result[2]
                    historyEnabled = result[3] == "true"
                }
                LaunchedEffect(pending) {
                    val request = pending ?: return@LaunchedEffect
                    val generation = HealthHistory.generation(app)
                    val saved = withContext(Dispatchers.IO) {
                        runCatching { HealthHistory.recordMaintenance(app, generation, request.first, request.second) }
                            .getOrDefault(false)
                    }
                    status = if (saved) "Feedback saved locally." else "Feedback not saved. Check history consent."
                    pending = null
                    revision++
                }
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Guardian", style = MaterialTheme.typography.headlineLarge)
                        Text("Device intelligence", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = { revision++ }) { Text("Refresh readings") }
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Current health", style = MaterialTheme.typography.titleLarge)
                                Text(health)
                            }
                        }
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Personal baseline", style = MaterialTheme.typography.titleLarge)
                                Text(baseline)
                            }
                        }
                        OutlinedButton(onClick = { finish() }) { Text("Back to chat, voice and privacy settings") }
                        Text("Maintenance feedback", style = MaterialTheme.typography.titleLarge)
                        Text("Record your own review outcome. Guardian has not performed or verified a repair.")
                        if (historyEnabled) {
                            for (item in listOf("storage_review", "battery_review", "performance_review")) {
                                Row {
                                    RadioButton(selected = category == item, onClick = { category = item })
                                    Text(item.replace('_', ' '), modifier = Modifier.padding(top = 12.dp))
                                }
                            }
                            for (item in listOf("user_reported_improved", "user_reported_not_improved", "outcome_unknown")) {
                                Row {
                                    RadioButton(selected = outcome == item, onClick = { outcome = item })
                                    Text(item.replace('_', ' '), modifier = Modifier.padding(top = 12.dp))
                                }
                            }
                            Button(enabled = pending == null, onClick = { pending = category to outcome }) {
                                Text("Save feedback")
                            }
                        } else Text("Enable local history from the main screen to save feedback.")
                        Text(status)
                        Text(maintenance)
                    }
                }
            }
        }
    }
}
