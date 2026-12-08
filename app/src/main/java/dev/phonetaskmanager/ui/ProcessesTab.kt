package dev.phonetaskmanager.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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

enum class AppSort(val label: String) { Name("Name"), Size("Size"), ScreenTime("Screen time today"), Data("Data (30 days)"), LastUsed("Last used") }

@Composable
fun ProcessesTab(vm: MainViewModel, state: AppsState, usageAccess: Boolean) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(AppFilter.User) }
    var sort by rememberSaveable { mutableStateOf(AppSort.Name) }
    var sortMenu by remember { mutableStateOf(false) }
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
                    AppSort.LastUsed -> list.sortedByDescending { state.lastUsed[it.pkg] ?: 0L }
                }
            }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (!usageAccess) {
            item { UsageAccessBanner("Seeing which apps are running, their sizes, screen time and data use") }
        }
        if (usageAccess && today != null) {
            val active = state.apps.filter { a ->
                today.inForegroundNow.contains(a.pkg) ||
                    state.services.containsKey(a.pkg) ||
                    (state.lastUsed[a.pkg] ?: 0L) > now - 15 * 60_000L ||
                    (today.lastUsed[a.pkg] ?: 0L) > now - 15 * 60_000L
            }.sortedByDescending { maxOf(today.lastUsed[it.pkg] ?: 0L, state.lastUsed[it.pkg] ?: 0L) }
            item {
                SectionCard("Running and recently active (${active.size})") {
                    if (active.isEmpty()) {
                        Text("Nothing in the last 15 minutes.", style = MaterialTheme.typography.bodyMedium)
                    }
                    active.forEach { a ->
                        val status = when {
                            today.inForegroundNow.contains(a.pkg) -> "On screen"
                            state.services.containsKey(a.pkg) -> "Running in background (foreground service)"
                            else -> {
                                val t = maxOf(today.lastUsed[a.pkg] ?: 0L, state.lastUsed[a.pkg] ?: 0L)
                                "Used ${Fmt.duration(now - t)} ago"
                            }
                        }
                        AppRow(vm, a, status, null) { selected = a }
                    }
                    NoteText(
                        "Android 7 and newer don't give apps a live process list. This comes from the usage log: what's on " +
                            "screen, apps running a foreground service (they show a notification), and apps used recently.",
                    )
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Search apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        items(AppFilter.entries.toList()) { f ->
                            FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                        }
                    }
                    Box {
                        AssistChip(onClick = { sortMenu = true }, label = { Text("Sort: ${sort.label}") })
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            AppSort.entries.forEach { s ->
                                val needsAccess = s != AppSort.Name
                                DropdownMenuItem(
                                    text = { Text(s.label + if (needsAccess && !usageAccess) " (needs Usage Access)" else "") },
                                    enabled = !needsAccess || usageAccess,
                                    onClick = {
                                        sort = s
                                        sortMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
                Text(
                    "${filtered.size} apps" + if (state.sizesLoading) " · measuring sizes…" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.sizesLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }
        if (state.loading) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }
        }
        items(filtered, key = { it.pkg }) { a ->
            val parts = buildList {
                state.sizes[a.pkg]?.let { add(Fmt.bytes(it.total)) }
                today?.foregroundMs?.get(a.pkg)?.let { add("${Fmt.duration(it)} today") }
                state.dataByUid30d[a.uid]?.takeIf { it.total > 0 }?.let { add("${Fmt.bytes(it.total)} data") }
            }
            Column(Modifier.padding(horizontal = 12.dp)) {
                AppRow(vm, a, parts.joinToString(" · ").ifEmpty { a.pkg }, a.versionName) { selected = a }
                HorizontalDivider()
            }
        }
    }

    selected?.let { a -> AppDetailSheet(vm, a, state, usageAccess) { selected = null } }
}

@Composable
private fun AppRow(vm: MainViewModel, a: AppEntry, line2: String, trailing: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(vm.repo, a.pkg)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(a.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                line2,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppDetailSheet(vm: MainViewModel, a: AppEntry, state: AppsState, usageAccess: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extra by produceState<AppExtra?>(initialValue = null, a.pkg) { value = vm.extra(a.pkg) }
    val df = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(vm.repo, a.pkg, 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(a.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(a.pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (a.launchable) Button(onClick = { launchApp(context, a.pkg) }) { Text("Open") }
                    OutlinedButton(onClick = { openAppInfo(context, a.pkg) }) { Text("Force stop / info") }
                    if (!a.isSystem || a.isUpdatedSystem) {
                        OutlinedButton(onClick = { uninstallApp(context, a.pkg) }) {
                            Text(if (a.isSystem) "Uninstall updates" else "Uninstall")
                        }
                    }
                }
                NoteText("Android doesn't let apps close other apps. Force stop opens the app's system page, where you can.")
                Spacer(Modifier.height(12.dp))
            }
            item {
                Text("Activity", style = MaterialTheme.typography.titleMedium)
                if (!usageAccess) {
                    Text("Turn on Usage Access to see screen time, size and data use.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    val t = state.today
                    InfoRow(
                        "Status",
                        when {
                            t?.inForegroundNow?.contains(a.pkg) == true -> "On screen"
                            state.services.containsKey(a.pkg) -> "Foreground service running"
                            else -> "Not on screen"
                        },
                    )
                    state.services[a.pkg]?.let { svc ->
                        InfoRow("Services", svc.joinToString("\n") { it.substringAfterLast('.') })
                    }
                    InfoRow("Screen time today", t?.foregroundMs?.get(a.pkg)?.let { Fmt.duration(it) } ?: "0 s")
                    InfoRow("Opened today", "${t?.opens?.get(a.pkg) ?: 0} times")
                    val last = maxOf(t?.lastUsed?.get(a.pkg) ?: 0L, state.lastUsed[a.pkg] ?: 0L)
                    InfoRow("Last used", if (last > 0) df.format(Date(last)) else "Not in the last 30 days")
                    val data = state.dataByUid30d[a.uid]
                    InfoRow("Wi-Fi data (30 days)", Fmt.bytes(data?.wifiBytes ?: 0))
                    InfoRow("Mobile data (30 days)", Fmt.bytes(data?.mobileBytes ?: 0))
                    if (a.uid < 10_000) NoteText("This is a system app sharing an ID with other system apps, so its data use is combined.")
                }
                Spacer(Modifier.height(12.dp))
            }
            item {
                Text("Storage", style = MaterialTheme.typography.titleMedium)
                val size = state.sizes[a.pkg]
                if (size == null) {
                    Text(
                        if (usageAccess) "Measuring…" else "Needs Usage Access.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    InfoRow("App", Fmt.bytes(size.appBytes))
                    InfoRow("User data", Fmt.bytes(size.dataBytes))
                    InfoRow("Cache (included in data)", Fmt.bytes(size.cacheBytes))
                    InfoRow("Total", Fmt.bytes(size.total))
                }
                Spacer(Modifier.height(12.dp))
            }
            item {
                Text("App details", style = MaterialTheme.typography.titleMedium)
                InfoRow("Version", "${a.versionName ?: "—"} (${a.versionCode})")
                InfoRow("Target Android API", a.targetSdk.toString())
                InfoRow("Minimum Android API", a.minSdk.toString())
                InfoRow("Installed", df.format(Date(a.installTime)))
                InfoRow("Updated", df.format(Date(a.updateTime)))
                InfoRow("Source", extra?.let { vm.repo.installerLabel(it.installer) } ?: "…")
                InfoRow("Type", if (a.isSystem) (if (a.isUpdatedSystem) "System app (updated)" else "System app") else "Installed by you")
                InfoRow("Enabled", if (a.enabled) "Yes" else "No (disabled)")
                extra?.let {
                    InfoRow("Permissions", "${it.grantedPermissions} granted of ${it.requestedPermissions} requested")
                    if (it.debuggable) InfoRow("Debuggable", "Yes")
                }
                InfoRow("Linux user ID", a.uid.toString())
                a.sourceDir?.let { InfoRow("APK path", it) }
            }
        }
    }
}
