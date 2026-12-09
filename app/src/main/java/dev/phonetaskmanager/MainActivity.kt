package dev.phonetaskmanager

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.phonetaskmanager.ui.AccessSheet
import dev.phonetaskmanager.ui.AlertsSheet
import dev.phonetaskmanager.ui.Accent
import dev.phonetaskmanager.ui.ActivityScreen
import dev.phonetaskmanager.ui.AppTheme
import dev.phonetaskmanager.ui.AppsScreen
import dev.phonetaskmanager.ui.DeviceScreen
import dev.phonetaskmanager.ui.LocalFrameTime
import dev.phonetaskmanager.ui.LocalTick
import dev.phonetaskmanager.ui.OverviewScreen
import dev.phonetaskmanager.ui.P
import dev.phonetaskmanager.ui.SpeedSheet
import dev.phonetaskmanager.ui.StorageScreen
import dev.phonetaskmanager.ui.Tick
import dev.phonetaskmanager.ui.Tone
import dev.phonetaskmanager.ui.Type
import dev.phonetaskmanager.ui.tap

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                MainScreen()
            }
        }
    }
}

private enum class Tab(val label: String, val icon: ImageVector, val tone: Tone) {
    Overview("Overview", Icons.Rounded.Speed, Accent.Cpu),
    Apps("Apps", Icons.Rounded.Apps, Accent.Apps),
    Activity("Activity", Icons.Rounded.Insights, Accent.Memory),
    Storage("Storage", Icons.Rounded.SdStorage, Accent.Storage),
    Device("Device", Icons.Rounded.PhoneAndroid, Accent.Sensors),
}

@Composable
fun MainScreen(vm: MainViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(Tab.Overview) }
    var showAccess by rememberSaveable { mutableStateOf(false) }
    var showSpeed by rememberSaveable { mutableStateOf(false) }
    var showAlerts by rememberSaveable { mutableStateOf(false) }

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
    val today by vm.today.collectAsStateWithLifecycle()
    val trend by vm.trend.collectAsStateWithLifecycle()
    val alerts by vm.alerts.collectAsStateWithLifecycle()

    // Save History readings and refresh the widget from the live samples, only while the app is on screen.
    LaunchedEffect(perf.timeMs) { vm.onSample(perf) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onResume() }

    val p = P
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val contentPadding = PaddingValues(top = top + 8.dp, bottom = bottom + 104.dp)
    val holder = rememberSaveableStateHolder()

    // One frame clock for every live chart: they read it while drawing, so they glide every frame
    // without recomposing the screens around them.
    val frameTime = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(speed) {
        if (speed != UpdateSpeed.Paused) {
            while (true) withFrameMillis { frameTime.longValue = SystemClock.elapsedRealtime() }
        }
    }

    CompositionLocalProvider(
        LocalTick provides Tick(perf.timeMs, speed.ms),
        LocalFrameTime provides frameTime,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(p.bg),
        ) {
            // A faint coloured wash at the top that follows the current tab.
            val wash by animateColorAsState(tab.tone.start.copy(alpha = if (p.dark) 0.14f else 0.08f), tween(500), label = "wash")
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(Brush.verticalGradient(listOf(wash, Color.Transparent))),
            )
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120)) },
                label = "tabs",
            ) { t ->
                holder.SaveableStateProvider(t.name) {
                    when (t) {
                        Tab.Overview -> OverviewScreen(
                            perf,
                            vm.monitor.cpu.static,
                            usageAccess,
                            monthData,
                            speed,
                            today,
                            trend,
                            contentPadding,
                            onSpeed = { showSpeed = true },
                            onInfo = { showAccess = true },
                            onAlerts = { showAlerts = true },
                            onTrendRange = { vm.loadTrend(it) },
                        )
                        Tab.Apps -> AppsScreen(vm, apps, usageAccess, contentPadding)
                        Tab.Activity -> ActivityScreen(vm, history, apps, usageAccess, contentPadding)
                        Tab.Storage -> StorageScreen(vm, perf.storage, apps, usageAccess, speedTest, speedRunning, contentPadding)
                        Tab.Device -> DeviceScreen(details, features, perf.uptimeMs, contentPadding)
                    }
                }
            }
            // Status bar scrim so content fades out under the clock.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(top + 12.dp)
                    .background(Brush.verticalGradient(listOf(p.bg, p.bg.copy(alpha = 0.85f), Color.Transparent))),
            )
            // Bottom scrim behind the floating bar.
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bottom + 110.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, p.bg.copy(alpha = 0.92f), p.bg))),
            )
            FloatingBar(
                tab,
                { tab = it },
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottom + 14.dp),
            )
        }
    }

    if (showAccess) AccessSheet(usageAccess) { showAccess = false }
    if (showAlerts) AlertsSheet(alerts, perf.battery, { vm.setAlerts(it) }) { showAlerts = false }
    if (showSpeed) {
        SpeedSheet(speed, { vm.speed.value = it; showSpeed = false }) { showSpeed = false }
    }
}

@Composable
private fun FloatingBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier) {
    val p = P
    val h = LocalHapticFeedback.current
    Row(
        modifier
            .shadow(24.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .background(p.surfaceHigh.copy(alpha = 0.96f))
            .border(1.dp, if (p.dark) Color(0x1FFFFFFF) else Color(0x14000000), CircleShape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEach { t ->
            val on = t == selected
            val bg by animateColorAsState(
                if (on) t.tone.start.copy(alpha = if (p.dark) 0.22f else 0.14f) else Color.Transparent,
                spring(stiffness = Spring.StiffnessMediumLow),
                label = "navBg",
            )
            val fg by animateColorAsState(if (on) (if (p.dark) t.tone.end else t.tone.start) else p.textSecondary, label = "navFg")
            Row(
                Modifier
                    .tap(haptic = false) {
                        if (!on) {
                            h.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(t)
                        }
                    }
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(t.icon, contentDescription = t.label, tint = fg, modifier = Modifier.size(22.dp))
                AnimatedVisibility(
                    on,
                    enter = expandHorizontally(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkHorizontally(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) + fadeOut(),
                ) {
                    Row {
                        Spacer(Modifier.width(8.dp))
                        Text(t.label, style = Type.BodySmall.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1)
                    }
                }
            }
        }
    }
}
