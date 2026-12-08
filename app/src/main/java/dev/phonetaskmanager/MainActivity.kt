package dev.phonetaskmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.phonetaskmanager.ui.AccessSheet
import dev.phonetaskmanager.ui.AppTheme
import dev.phonetaskmanager.ui.DetailsTab
import dev.phonetaskmanager.ui.HistoryTab
import dev.phonetaskmanager.ui.PerformanceTab
import dev.phonetaskmanager.ui.ProcessesTab
import dev.phonetaskmanager.ui.SensorsTab
import dev.phonetaskmanager.ui.StorageTab

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                MainScreen()
            }
        }
    }
}

private val tabs = listOf("Performance", "Processes", "App history", "Storage", "Sensors", "Details")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: MainViewModel = viewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var showAccess by rememberSaveable { mutableStateOf(false) }

    val perf by vm.perf.collectAsStateWithLifecycle()
    val usageAccess by vm.usageAccess.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val details by vm.details.collectAsStateWithLifecycle()
    val features by vm.features.collectAsStateWithLifecycle()
    val speed by vm.speed.collectAsStateWithLifecycle()
    val speedTest by vm.speedTest.collectAsStateWithLifecycle()
    val speedRunning by vm.speedTestRunning.collectAsStateWithLifecycle()
    val monthData by vm.monthData.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onResume() }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Task Manager") },
                    actions = {
                        IconButton(onClick = { vm.loadApps(); vm.loadHistory(history.range) }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh apps")
                        }
                        IconButton(onClick = { showAccess = true }) {
                            Icon(Icons.Filled.Info, contentDescription = "What this app can see")
                        }
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Update speed")
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                Text(
                                    "Update speed",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                                UpdateSpeed.entries.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(s.label) },
                                        leadingIcon = { RadioButton(selected = speed == s, onClick = null) },
                                        onClick = {
                                            vm.speed.value = s
                                            menu = false
                                        },
                                    )
                                }
                            }
                        }
                    },
                )
                ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                    tabs.forEachIndexed { i, title ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
                    }
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            when (tab) {
                0 -> PerformanceTab(perf, vm.monitor.cpu.static, usageAccess, monthData) { }
                1 -> ProcessesTab(vm, apps, usageAccess)
                2 -> HistoryTab(vm, history, apps, usageAccess)
                3 -> StorageTab(vm, perf.storage, apps, usageAccess, speedTest, speedRunning)
                4 -> SensorsTab()
                5 -> DetailsTab(details, features, perf.uptimeMs)
            }
        }
    }

    if (showAccess) AccessSheet(usageAccess) { showAccess = false }
}
