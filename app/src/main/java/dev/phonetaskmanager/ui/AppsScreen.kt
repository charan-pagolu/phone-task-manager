package dev.phonetaskmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.phonetaskmanager.AppsState
import dev.phonetaskmanager.MainViewModel
import dev.phonetaskmanager.core.Fmt
import dev.phonetaskmanager.data.AppEntry
import dev.phonetaskmanager.data.AppExtra
import java.text.DateFormat
import java.util.Date

enum class AppFilter(val label: String) { User("Your apps"), System("System"), All("All") }

enum class AppSort(val label: String) { Name("Name"), Size("Size"), ScreenTime("Screen time"), Data("Data · 30d"), LastUsed("Recent") }

private const val ACTIVE_WINDOW_MS = 15 * 60_000L

@Composable
fun AppsScreen(vm: MainViewModel, state: AppsState, usageAccess: Boolean, contentPadding: PaddingValues) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(AppFilter.User) }
    var sort by rememberSaveable { mutableStateOf(AppSort.Name) }
    var selected by remember { mutableStateOf<AppEntry?>(null) }

    val now = System.currentTimeMillis()
    val today = state.today
    val filtered = remember(state, query, filter, sort) {
        state.apps
            .filter {
                when (filter) {
                    AppFilter.User -> !it.isSystem || it.isUpdatedSystem && it.launchable
                    AppFilter.System -> it.isSystem
                    AppFilter.All -> true
                }
            }
            .filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }
            .let { list ->
                when (sort) {
                    AppSort.Name -> list
                    AppSort.Size -> list.sortedByDescending { state.sizes[it.pkg]?.total ?: -1L }
                    AppSort.ScreenTime -> list.sortedByDescending { today?.foregroundMs?.get(it.pkg) ?: 0L }
                    AppSort.Data -> list.sortedByDescending { state.dataByUid30d[it.uid]?.total ?: 0L }
                    AppSort.LastUsed -> list.sortedByDescending { maxOf(state.lastUsed[it.pkg] ?: 0L, today?.lastUsed?.get(it.pkg) ?: 0L) }
                }
            }
    }
    val active = remember(state, now / 60_000) {
        if (today == null) {
            emptyList()
        } else {
            state.apps.filter { a ->
                today.inForegroundNow.contains(a.pkg) ||
                    state.services.containsKey(a.pkg) ||
                    (state.lastUsed[a.pkg] ?: 0L) > now - ACTIVE_WINDOW_MS ||
                    (today.lastUsed[a.pkg] ?: 0L) > now - ACTIVE_WINDOW_MS
            }.sortedByDescending { maxOf(today.lastUsed[it.pkg] ?: 0L, state.lastUsed[it.pkg] ?: 0L) }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            ScreenHeader(
                "Apps",
                if (state.loading) "Loading…" else "${state.apps.size} installed" + if (state.sizesLoading) " · measuring sizes" else "",
            ) {
                RoundIconButton(Icons.Rounded.Refresh, "Refresh apps", { vm.loadApps() })
            }
        }
        if (!usageAccess) {
            item { UsageAccessCard("Seeing which apps are active, their sizes, screen time and data use", Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) }
        }
        if (usageAccess && today != null) {
            item {
                SectionTitle("Active now") {
                    Chip("${active.size}", tone = Accent.Apps)
                }
            }
            item {
                if (active.isEmpty()) {
                    Callout("Nothing in the last 15 minutes.", Modifier.padding(horizontal = 16.dp))
                } else {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(active, key = { it.pkg }) { a ->
                            val (label, tone) = when {
                                today.inForegroundNow.contains(a.pkg) -> "On screen" to Accent.Battery
                                state.services.containsKey(a.pkg) -> "Background" to Accent.Network
                                else -> {
                                    val t = maxOf(today.lastUsed[a.pkg] ?: 0L, state.lastUsed[a.pkg] ?: 0L)
                                    ago(now - t) to Accent.Apps
                                }
                            }
                            ActiveCard(vm, a, label, tone) { selected = a }
                        }
                    }
                }
            }
            item {
                Text(
                    "Android has no live process list for apps since Android 7. Active means on screen, running a foreground service, or used in the last 15 minutes.",
                    style = Type.BodySmall,
                    color = P.textMuted,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                )
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SearchField(query, { query = it }, "Search ${state.apps.size} apps")
                Segmented(AppFilter.entries.map { it.label }, filter.ordinal, { filter = AppFilter.entries[it] }, tone = Accent.Apps)
            }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(AppSort.entries.toList()) { s ->
                    val enabled = s == AppSort.Name || usageAccess
                    SortChip(s.label, sort == s, enabled) { if (enabled) sort = s }
                }
            }
        }
        if (state.loading) {
            items(8) { i -> SkeletonRow(i == 0, i == 7) }
        } else if (filtered.isEmpty()) {
            item { EmptyState(Icons.Rounded.Search, "No apps match", if (query.isNotBlank()) "Try another name." else null) }
        }
        itemsIndexed(filtered, key = { _, a -> a.pkg }) { i, a ->
            val metric = when (sort) {
                AppSort.Name, AppSort.Size -> state.sizes[a.pkg]?.let { Fmt.bytes(it.total) }
                AppSort.ScreenTime -> today?.foregroundMs?.get(a.pkg)?.let { Fmt.duration(it) }
                AppSort.Data -> state.dataByUid30d[a.uid]?.takeIf { it.total > 0 }?.let { Fmt.bytes(it.total) }
                AppSort.LastUsed -> maxOf(state.lastUsed[a.pkg] ?: 0L, today?.lastUsed?.get(a.pkg) ?: 0L).takeIf { it > 0 }?.let { ago(now - it) }
            }
            val sub = buildList {
                a.versionName?.let { add("v$it") }
                if (a.isSystem) add("System")
                if (!a.enabled) add("Disabled")
                today?.foregroundMs?.get(a.pkg)?.takeIf { sort != AppSort.ScreenTime }?.let { add("${Fmt.duration(it)} today") }
            }.joinToString(" · ").ifEmpty { a.pkg }
            GroupedRow(first = i == 0, last = i == filtered.size - 1, modifier = Modifier.animateItem()) {
                AppRowContent(vm, a, sub, metric) { selected = a }
            }
        }
    }

    selected?.let { a -> AppDetailSheet(vm, a, state, usageAccess) { selected = null } }
}

@Composable
private fun SortChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val p = P
    Box(
        Modifier
            .tap(onClick = onClick)
            .clip(CircleShape)
            .background(if (selected) Accent.Apps.soft(if (p.dark) 0.22f else 0.14f) else p.surfaceHigh)
            .border(1.dp, if (selected) Accent.Apps.start.copy(alpha = 0.5f) else p.hairline, CircleShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            style = Type.BodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = when {
                !enabled -> p.textMuted.copy(alpha = 0.6f)
                selected -> if (p.dark) Accent.Apps.end else Accent.Apps.start
                else -> p.textSecondary
            },
        )
    }
}

@Composable
private fun ActiveCard(vm: MainViewModel, a: AppEntry, status: String, tone: Tone, onClick: () -> Unit) {
    val p = P
    Column(
        Modifier
            .width(112.dp)
            .tap(onClick = onClick)
            .clip(TileShape)
            .background(p.surface)
            .border(1.dp, p.hairline, TileShape)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            AppIcon(vm.repo, a.pkg, 48.dp)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(p.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(tone.brush),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(a.label, style = Type.BodySmall.copy(fontWeight = FontWeight.SemiBold), color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(status, style = Type.BodySmall.copy(fontSize = Type.Label.fontSize), color = if (p.dark) tone.end else tone.start, maxLines = 1)
    }
}

/** A row in an inset grouped list: the first and last rows round the group's corners. */
@Composable
fun GroupedRow(first: Boolean, last: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val p = P
    val shape = RoundedCornerShape(
        topStart = if (first) 24.dp else 0.dp,
        topEnd = if (first) 24.dp else 0.dp,
        bottomStart = if (last) 24.dp else 0.dp,
        bottomEnd = if (last) 24.dp else 0.dp,
    )
    Column(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(p.surface),
    ) {
        content()
        if (!last) {
            Box(
                Modifier
                    .padding(start = 74.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(p.hairline),
            )
        }
    }
}

@Composable
private fun AppRowContent(vm: MainViewModel, a: AppEntry, sub: String, metric: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .tap(haptic = false, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(vm.repo, a.pkg, 42.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(a.label, style = Type.Body.copy(fontWeight = FontWeight.Medium), color = P.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = Type.BodySmall, color = P.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (metric != null) {
            Spacer(Modifier.width(8.dp))
            Text(metric, style = Type.ValueSmall.copy(fontSize = Type.BodySmall.fontSize), color = P.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun SkeletonRow(first: Boolean, last: Boolean) {
    GroupedRow(first, last) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .shimmer(),
            )
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .width(140.dp)
                        .height(12.dp)
                        .clip(CircleShape)
                        .shimmer(),
                )
                Box(
                    Modifier
                        .width(90.dp)
                        .height(10.dp)
                        .clip(CircleShape)
                        .shimmer(),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Detail sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppDetailSheet(vm: MainViewModel, a: AppEntry, state: AppsState, usageAccess: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val p = P
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extra by produceState<AppExtra?>(initialValue = null, a.pkg) { value = vm.extra(a.pkg) }
    val df = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val dOnly = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = p.bg,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    AppIcon(vm.repo, a.pkg, 76.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(a.label, style = Type.Heading.copy(fontSize = Type.Title.fontSize * 0.75f), color = p.text, maxLines = 2)
                    Text(a.pkg, style = Type.BodySmall, color = p.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(10.dp))
                    val t = state.today
                    val (status, tone) = when {
                        t?.inForegroundNow?.contains(a.pkg) == true -> "On screen" to Accent.Battery
                        state.services.containsKey(a.pkg) -> "Running in background" to Accent.Network
                        !a.enabled -> "Disabled" to Accent.Upload
                        else -> (if (a.isSystem) "System app" else "Installed by you") to Accent.Apps
                    }
                    Chip(status, tone = tone)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (a.launchable) {
                        PillButton("Open", { launchApp(context, a.pkg) }, Modifier.weight(1f), Icons.Rounded.PlayArrow, Accent.Apps)
                    }
                    PillButton("App info", { openAppInfo(context, a.pkg) }, Modifier.weight(1f), Icons.AutoMirrored.Rounded.OpenInNew, primary = false)
                    if (!a.isSystem || a.isUpdatedSystem) {
                        PillButton(
                            if (a.isSystem) "Updates" else "Uninstall",
                            { uninstallApp(context, a.pkg) },
                            Modifier.weight(1f),
                            Icons.Rounded.Delete,
                            primary = false,
                            danger = true,
                        )
                    }
                }
            }
            item {
                Text(
                    "Android doesn't let apps close other apps. App info opens the system page, where Force stop lives.",
                    style = Type.BodySmall,
                    color = p.textMuted,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            if (!usageAccess) {
                item { UsageAccessCard("Screen time, size and data use") }
            } else {
                item {
                    val t = state.today
                    val data = state.dataByUid30d[a.uid]
                    val last = maxOf(t?.lastUsed?.get(a.pkg) ?: 0L, state.lastUsed[a.pkg] ?: 0L)
                    TileGrid(
                        listOf(
                            TileData("Screen today", t?.foregroundMs?.get(a.pkg)?.let { Fmt.duration(it) } ?: "0 s", tone = Accent.Cpu),
                            TileData("Opened today", "${t?.opens?.get(a.pkg) ?: 0}×", tone = Accent.Memory),
                            TileData("Data · 30 days", Fmt.bytes(data?.total ?: 0), tone = Accent.Network, sub = data?.let { "Wi-Fi ${Fmt.bytes(it.wifiBytes)} · mobile ${Fmt.bytes(it.mobileBytes)}" }),
                            TileData("Last used", if (last > 0) dOnly.format(Date(last)) else "Over 30 days", tone = Accent.Battery),
                        ),
                    )
                }
                state.services[a.pkg]?.let { svc ->
                    item { InfoGroup(listOf("Services running" to svc.joinToString("\n") { it.substringAfterLast('.') })) }
                }
                item {
                    val size = state.sizes[a.pkg]
                    Panel(tone = Accent.Storage) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Overline("Storage", Modifier.weight(1f))
                            Text(size?.let { Fmt.bytes(it.total) } ?: "Measuring…", style = Type.ValueSmall, color = p.text)
                        }
                        if (size != null) {
                            Spacer(Modifier.height(12.dp))
                            val userData = (size.dataBytes - size.cacheBytes).coerceAtLeast(0)
                            StackedBar(
                                listOf(
                                    size.appBytes.toFloat() to Accent.Storage.start,
                                    userData.toFloat() to Accent.Storage.end,
                                    size.cacheBytes.toFloat() to Accent.Network.start,
                                ),
                                size.total.toFloat().coerceAtLeast(1f),
                                height = 12.dp,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                LegendSmall(Accent.Storage.start, "App ${Fmt.bytes(size.appBytes)}")
                                LegendSmall(Accent.Storage.end, "Data ${Fmt.bytes(userData)}")
                                LegendSmall(Accent.Network.start, "Cache ${Fmt.bytes(size.cacheBytes)}")
                            }
                        }
                    }
                }
                if (a.uid < 10_000) {
                    item { Callout("This system app shares an ID with other system apps, so its data use is combined.") }
                }
            }
            item {
                InfoGroup(
                    buildList {
                        add("Version" to "${a.versionName ?: "—"} (${a.versionCode})")
                        add("Target Android" to "API ${a.targetSdk}")
                        add("Minimum Android" to "API ${a.minSdk}")
                        add("Installed" to df.format(Date(a.installTime)))
                        add("Updated" to df.format(Date(a.updateTime)))
                        add("Source" to (extra?.let { vm.repo.installerLabel(it.installer) } ?: "…"))
                        add("Type" to if (a.isSystem) (if (a.isUpdatedSystem) "System app (updated)" else "System app") else "Installed by you")
                        add("Enabled" to if (a.enabled) "Yes" else "No")
                        extra?.let {
                            add("Permissions" to "${it.grantedPermissions} of ${it.requestedPermissions} granted")
                            if (it.debuggable) add("Debuggable" to "Yes")
                        }
                        add("Linux user ID" to a.uid.toString())
                        a.sourceDir?.let { add("APK path" to it) }
                    },
                )
            }
            item {
                Text("Long-press any row to copy it.", style = Type.BodySmall, color = p.textMuted, modifier = Modifier.padding(horizontal = 8.dp))
            }
        }
    }
}

@Composable
fun LegendSmall(color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        Text(text, style = Type.BodySmall.copy(fontSize = Type.Label.fontSize, fontFeatureSettings = "tnum"), color = P.textSecondary, maxLines = 1)
    }
}

fun ago(ms: Long): String {
    val m = ms / 60_000
    return when {
        m < 1 -> "Just now"
        m < 60 -> "$m min ago"
        m < 24 * 60 -> "${m / 60} h ago"
        else -> "${m / (24 * 60)} d ago"
    }
}
