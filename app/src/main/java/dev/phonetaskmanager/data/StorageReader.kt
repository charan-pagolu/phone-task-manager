package dev.phonetaskmanager.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.os.storage.StorageManager
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class VolumeRow(
    val name: String,
    val primary: Boolean,
    val removable: Boolean,
    val emulated: Boolean,
    val state: String,
    val totalBytes: Long?,
    val freeBytes: Long?,
)

data class StorageSnapshot(
    val totalBytes: Long = 0,
    val freeBytes: Long = 0,
    val volumes: List<VolumeRow> = emptyList(),
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0)
    val usedFraction: Double get() = if (totalBytes > 0) usedBytes.toDouble() / totalBytes else 0.0
}

data class SpeedTestResult(val writeMBps: Double, val readMBps: Double, val sizeMb: Int)

class StorageReader(private val context: Context) {
    private val ssm = requireNotNull(context.getSystemService(StorageStatsManager::class.java))
    private val sm = requireNotNull(context.getSystemService(StorageManager::class.java))

    fun read(): StorageSnapshot {
        // StorageStatsManager reports the size the way Settings does (the whole flash chip, not just the data partition).
        val total = runCatching { ssm.getTotalBytes(StorageManager.UUID_DEFAULT) }.getOrNull()
        val free = runCatching { ssm.getFreeBytes(StorageManager.UUID_DEFAULT) }.getOrNull()
        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val volumes = runCatching {
            sm.storageVolumes.map { v ->
                val dir: File? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) v.directory else null
                val vs = dir?.let { d -> runCatching { StatFs(d.path) }.getOrNull() }
                VolumeRow(
                    name = v.getDescription(context),
                    primary = v.isPrimary,
                    removable = v.isRemovable,
                    emulated = v.isEmulated,
                    state = v.state,
                    totalBytes = vs?.totalBytes,
                    freeBytes = vs?.availableBytes,
                )
            }
        }.getOrDefault(emptyList())
        return StorageSnapshot(
            totalBytes = total ?: stat?.totalBytes ?: 0,
            freeBytes = free ?: stat?.availableBytes ?: 0,
            volumes = volumes,
        )
    }

    /**
     * Android gives apps no disk activity counters (/proc/diskstats is blocked), so this measures speed directly:
     * writes a temporary file to the app's own cache, flushes it to flash, reads it back and deletes it.
     */
    fun speedTest(sizeMb: Int = 128): SpeedTestResult {
        val file = File(context.cacheDir, "speedtest.tmp")
        val buf = ByteArray(1024 * 1024) { (it * 31).toByte() }
        try {
            val w0 = SystemClock.elapsedRealtimeNanos()
            FileOutputStream(file).use { out ->
                repeat(sizeMb) { out.write(buf) }
                out.flush()
                out.fd.sync()
            }
            val w1 = SystemClock.elapsedRealtimeNanos()
            val r0 = SystemClock.elapsedRealtimeNanos()
            FileInputStream(file).use { input ->
                while (input.read(buf) > 0) { /* read through */ }
            }
            val r1 = SystemClock.elapsedRealtimeNanos()
            return SpeedTestResult(
                writeMBps = sizeMb / ((w1 - w0) / 1e9).coerceAtLeast(1e-6),
                readMBps = sizeMb / ((r1 - r0) / 1e9).coerceAtLeast(1e-6),
                sizeMb = sizeMb,
            )
        } finally {
            file.delete()
        }
    }
}
