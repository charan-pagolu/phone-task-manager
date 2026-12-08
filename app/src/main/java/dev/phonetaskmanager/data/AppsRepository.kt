package dev.phonetaskmanager.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import dev.phonetaskmanager.core.UsageEvt
import dev.phonetaskmanager.core.UsageMath
import dev.phonetaskmanager.core.UsageSummary

data class AppEntry(
    val pkg: String,
    val label: String,
    val uid: Int,
    val isSystem: Boolean,
    val isUpdatedSystem: Boolean,
    val enabled: Boolean,
    val launchable: Boolean,
    val versionName: String?,
    val versionCode: Long,
    val targetSdk: Int,
    val minSdk: Int,
    val installTime: Long,
    val updateTime: Long,
    val sourceDir: String?,
    val category: Int,
)

data class AppSize(val appBytes: Long, val dataBytes: Long, val cacheBytes: Long) {
    val total: Long get() = appBytes + dataBytes
}

data class DataUse(val wifiBytes: Long = 0, val mobileBytes: Long = 0) {
    val total: Long get() = wifiBytes + mobileBytes
}

data class AppExtra(
    val installer: String?,
    val requestedPermissions: Int,
    val grantedPermissions: Int,
    val debuggable: Boolean,
)

/** Everything about installed apps. Per-app sizes, screen time and data use need Usage Access. */
class AppsRepository(private val context: Context) {
    private val pm: PackageManager = context.packageManager
    private val usm = context.getSystemService(UsageStatsManager::class.java)
    private val ssm = context.getSystemService(StorageStatsManager::class.java)
    private val nsm = context.getSystemService(NetworkStatsManager::class.java)
    private val iconCache = LruCache<String, Bitmap>(250)

    fun hasUsageAccess(): Boolean {
        val aom = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            aom.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            aom.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    private fun packages(flags: Int): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(flags)
        }

    fun loadInstalled(): List<AppEntry> = packages(0).mapNotNull { p ->
        val ai: ApplicationInfo = p.applicationInfo ?: return@mapNotNull null
        AppEntry(
            pkg = p.packageName,
            label = runCatching { ai.loadLabel(pm).toString() }.getOrDefault(p.packageName),
            uid = ai.uid,
            isSystem = ai.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            isUpdatedSystem = ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
            enabled = ai.enabled,
            launchable = pm.getLaunchIntentForPackage(p.packageName) != null,
            versionName = p.versionName,
            versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                p.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                p.versionCode.toLong()
            },
            targetSdk = ai.targetSdkVersion,
            minSdk = ai.minSdkVersion,
            installTime = p.firstInstallTime,
            updateTime = p.lastUpdateTime,
            sourceDir = ai.sourceDir,
            category = ai.category,
        )
    }.sortedBy { it.label.lowercase() }

    fun cachedIcon(pkg: String): Bitmap? = iconCache.get(pkg)

    fun icon(pkg: String, sizePx: Int): Bitmap? {
        iconCache.get(pkg)?.let { return it }
        val bmp = runCatching { pm.getApplicationIcon(pkg).toBitmap(sizePx, sizePx) }.getOrNull() ?: return null
        iconCache.put(pkg, bmp)
        return bmp
    }

    /** App, data and cache size of one app. Throws SecurityException without Usage Access. */
    fun size(pkg: String): AppSize? {
        val stats = runCatching {
            ssm?.queryStatsForPackage(StorageManager.UUID_DEFAULT, pkg, Process.myUserHandle())
        }.getOrNull() ?: return null
        val cache = stats.cacheBytes +
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) stats.externalCacheBytes else 0L
        return AppSize(stats.appBytes, stats.dataBytes, cache)
    }

    /** The usage event log between two times, oldest first. Android keeps only a few days of it. */
    fun events(start: Long, end: Long): List<UsageEvt> {
        val ue = runCatching { usm?.queryEvents(start, end) }.getOrNull() ?: return emptyList()
        val out = ArrayList<UsageEvt>()
        val e = UsageEvents.Event()
        while (ue.hasNextEvent()) {
            ue.getNextEvent(e)
            out.add(UsageEvt(e.packageName ?: continue, e.eventType, e.timeStamp, e.className))
        }
        return out
    }

    fun usageSummary(start: Long, end: Long): UsageSummary = UsageMath.summarize(events(start, end), start, end)

    /** Foreground time per app over a longer period, from Android's daily/weekly usage buckets (approximate). */
    fun aggregateForeground(start: Long, end: Long): Map<String, Long> =
        runCatching { usm?.queryAndAggregateUsageStats(start, end) }.getOrNull()
            ?.mapValues { it.value.totalTimeInForeground }
            ?.filterValues { it > 0 }
            .orEmpty()

    fun aggregateLastUsed(start: Long, end: Long): Map<String, Long> =
        runCatching { usm?.queryAndAggregateUsageStats(start, end) }.getOrNull()
            ?.mapValues { it.value.lastTimeUsed }
            ?.filterValues { it > 0 }
            .orEmpty()

    /** Whole-phone data use for a period (bytes in + out), or null without Usage Access. */
    @Suppress("DEPRECATION")
    fun deviceDataUse(start: Long, end: Long): DataUse? {
        val n = nsm ?: return null
        val wifi = runCatching {
            n.querySummaryForDevice(ConnectivityManager.TYPE_WIFI, null, start, end)
        }.getOrNull()
        val mobile = runCatching {
            n.querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, start, end)
        }.getOrNull()
        if (wifi == null && mobile == null) return null
        return DataUse(
            wifiBytes = wifi?.let { it.rxBytes + it.txBytes } ?: 0,
            mobileBytes = mobile?.let { it.rxBytes + it.txBytes } ?: 0,
        )
    }

    /** Data use per app UID for a period. */
    @Suppress("DEPRECATION")
    fun dataUseByUid(start: Long, end: Long): Map<Int, DataUse> {
        val n = nsm ?: return emptyMap()
        val wifi = sumByUid(n, ConnectivityManager.TYPE_WIFI, start, end)
        val mobile = sumByUid(n, ConnectivityManager.TYPE_MOBILE, start, end)
        return (wifi.keys + mobile.keys).associateWith { uid ->
            DataUse(wifiBytes = wifi[uid] ?: 0, mobileBytes = mobile[uid] ?: 0)
        }
    }

    private fun sumByUid(n: NetworkStatsManager, type: Int, start: Long, end: Long): Map<Int, Long> {
        val out = HashMap<Int, Long>()
        val stats: NetworkStats = runCatching { n.querySummary(type, null, start, end) }.getOrNull() ?: return out
        try {
            val b = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(b)
                out[b.uid] = (out[b.uid] ?: 0L) + b.rxBytes + b.txBytes
            }
        } finally {
            stats.close()
        }
        return out
    }

    fun extra(pkg: String): AppExtra? = runCatching {
        val info: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
        }
        val requested = info.requestedPermissions?.size ?: 0
        val flags = info.requestedPermissionsFlags
        val granted = flags?.count { it and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0 } ?: 0
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { pm.getInstallSourceInfo(pkg).installingPackageName }.getOrNull()
        } else {
            @Suppress("DEPRECATION")
            runCatching { pm.getInstallerPackageName(pkg) }.getOrNull()
        }
        AppExtra(
            installer = installer,
            requestedPermissions = requested,
            grantedPermissions = granted,
            debuggable = (info.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_DEBUGGABLE != 0,
        )
    }.getOrNull()

    fun installerLabel(installerPkg: String?): String {
        val pkg = installerPkg ?: return "Unknown / preinstalled"
        return when (pkg) {
            "com.android.vending" -> "Google Play Store"
            "com.sec.android.app.samsungapps" -> "Galaxy Store"
            "com.amazon.venezia" -> "Amazon Appstore"
            "com.google.android.packageinstaller", "com.android.packageinstaller" -> "Installed from a file (sideloaded)"
            "com.android.shell" -> "Installed over ADB"
            else -> runCatching {
                @Suppress("DEPRECATION")
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
        }
    }
}
