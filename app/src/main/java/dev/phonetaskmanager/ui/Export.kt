package dev.phonetaskmanager.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import dev.phonetaskmanager.TrendRange
import dev.phonetaskmanager.TrendState
import dev.phonetaskmanager.core.Report
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What one export holds: the file name, the CSV and a short summary. */
private class ExportData(val fileName: String, val csv: String, val summary: String, val subject: String)

private fun exportData(t: TrendState): ExportData {
    val week = t.range == TrendRange.Week
    val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val rowFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val now = System.currentTimeMillis()
    val period = if (week) {
        "${dateFmt.format(Date(t.startMs))} to ${dateFmt.format(Date(now))}"
    } else {
        dateFmt.format(Date(t.startMs))
    }
    val title = if (week) "Phone history, past 7 days" else "Phone history, today"
    return ExportData(
        fileName = Report.fileName(dateFmt.format(Date(now)), if (week) "7 days" else "today"),
        csv = Report.csv(t.points) { rowFmt.format(Date(it)) },
        summary = Report.summary(t.points, title, period),
        subject = "$title ($period)",
    )
}

// Excel needs this mark to read the °C sign correctly; Sheets and Numbers ignore it.
private const val UTF8_BOM = "﻿"

private object Exporter {
    private const val DIR = "exports"

    /** Writes the CSV into the app's private cache, replacing any earlier export, and returns a link other apps can read. */
    fun writeForSharing(context: Context, data: ExportData): Uri {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, data.fileName)
        file.writeText(UTF8_BOM + data.csv)
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    fun share(context: Context, data: ExportData, uri: Uri) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/csv")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, data.subject)
            .putExtra(Intent.EXTRA_TEXT, data.summary)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Carries the read permission through the share sheet to the app you pick.
        send.clipData = ClipData.newRawUri(data.fileName, uri)
        safeStart(context, Intent.createChooser(send, "Share phone history"))
    }

    fun save(context: Context, data: ExportData, uri: Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write((UTF8_BOM + data.csv).toByteArray()) } != null
    }.getOrDefault(false)
}

/** Share or save the History page's readings. Nothing is sent anywhere unless you pick an app to send it to. */
@Composable
fun ExportPanel(t: TrendState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by rememberUpdatedState(t)
    val week = t.range == TrendRange.Week

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { Exporter.save(context, exportData(state), uri) }
                Toast.makeText(context, if (ok) "Saved" else "Couldn't save the file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Panel(modifier, tone = Accent.Network) {
        Overline("Export")
        Spacer(Modifier.height(6.dp))
        Text(
            "Your ${if (week) "past 7 days" else "readings from today"} as a spreadsheet file (CSV), with a short summary. " +
                "It opens in Google Sheets, Excel or Numbers. Nothing leaves your phone unless you pick an app to send it to.",
            style = Type.BodySmall,
            color = P.textSecondary,
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                "Share",
                onClick = {
                    scope.launch {
                        val data = withContext(Dispatchers.Default) { exportData(state) }
                        val uri = withContext(Dispatchers.IO) { runCatching { Exporter.writeForSharing(context, data) }.getOrNull() }
                        if (uri == null) {
                            Toast.makeText(context, "Couldn't prepare the file", Toast.LENGTH_SHORT).show()
                        } else {
                            Exporter.share(context, data, uri)
                        }
                    }
                },
                icon = Icons.Rounded.Share,
                tone = Accent.Network,
            )
            PillButton(
                "Save to Files",
                onClick = { saver.launch(exportData(state).fileName) },
                icon = Icons.Rounded.Download,
                tone = Accent.Network,
                primary = false,
            )
        }
    }
}
