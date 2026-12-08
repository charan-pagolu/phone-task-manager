package dev.phonetaskmanager.data

import android.app.ActivityManager
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import dev.phonetaskmanager.core.Fmt
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.sqrt

data class InfoSection(val title: String, val rows: List<Pair<String, String>>)

/** Static facts about the phone for the Details tab. Nothing here needs a permission. */
class DeviceInfoReader(private val context: Context) {

    fun read(cpu: CpuStatic, coreCount: Int, mem: MemSnapshot): List<InfoSection> = listOf(
        device(),
        android(),
        processor(cpu, coreCount),
        memory(mem),
        display(),
        cameras(),
        graphics(),
        security(),
        locale(),
    ).filter { it.rows.isNotEmpty() }

    private fun device() = InfoSection(
        "Device",
        listOf(
            "Model" to Build.MODEL,
            "Manufacturer" to Build.MANUFACTURER,
            "Brand" to Build.BRAND,
            "Device codename" to Build.DEVICE,
            "Product" to Build.PRODUCT,
            "Board" to Build.BOARD,
            "Hardware" to Build.HARDWARE,
        ) + if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf("SKU" to Build.SKU, "ODM SKU" to Build.ODM_SKU)
        } else {
            emptyList()
        },
    )

    private fun android(): InfoSection {
        val rows = mutableListOf(
            "Android version" to Build.VERSION.RELEASE,
            "API level" to Build.VERSION.SDK_INT.toString(),
            "Security patch" to Build.VERSION.SECURITY_PATCH,
            "Build number" to Build.DISPLAY,
            "Build ID" to Build.ID,
            "Incremental" to Build.VERSION.INCREMENTAL,
            "Build type" to "${Build.TYPE} (${Build.TAGS})",
            "Build date" to DateFormat.getDateTimeInstance().format(Date(Build.TIME)),
            "Fingerprint" to Build.FINGERPRINT,
            "Bootloader" to Build.BOOTLOADER,
            "Baseband (radio)" to (Build.getRadioVersion() ?: "—"),
            "Kernel" to (System.getProperty("os.version") ?: "—"),
            "Java VM" to "${System.getProperty("java.vm.name") ?: "ART"} ${System.getProperty("java.vm.version") ?: ""}",
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val pc = Build.VERSION.MEDIA_PERFORMANCE_CLASS
            rows += "Media performance class" to if (pc > 0) pc.toString() else "Not declared"
        }
        return InfoSection("Android", rows)
    }

    private fun processor(cpu: CpuStatic, coreCount: Int): InfoSection {
        val rows = mutableListOf(
            "Chip (SoC)" to cpu.socName,
            "Cores" to coreCount.toString(),
            "Instruction sets (ABIs)" to cpu.abis.joinToString(", "),
        )
        val names = cpu.coreNames.filterNotNull()
        if (names.isNotEmpty()) {
            rows += "Core types" to names.groupingBy { it }.eachCount().entries
                .joinToString(" + ") { "${it.value}× ${it.key}" }
        }
        cpu.info?.hardware?.let { rows += "Hardware (cpuinfo)" to it }
        cpu.info?.features?.takeIf { it.isNotEmpty() }?.let { rows += "CPU features" to it.joinToString(" ") }
        rows += "Overall CPU usage readable" to if (cpu.procStatReadable) "Yes" else "No (hidden by Android 8+)"
        return InfoSection("Processor", rows)
    }

    private fun memory(mem: MemSnapshot): InfoSection {
        val am = context.getSystemService(ActivityManager::class.java)
        val rows = mutableListOf(
            "RAM (usable)" to Fmt.bytes(mem.totalBytes),
        )
        mem.advertisedBytes?.let { rows += "RAM (advertised)" to Fmt.bytes(it, 0) }
        if (am != null) {
            rows += "Per-app memory limit" to "${am.memoryClass} MB (large: ${am.largeMemoryClass} MB)"
        }
        rows += "Low-RAM device" to if (mem.lowRamDevice) "Yes" else "No"
        mem.swapTotalBytes?.takeIf { it > 0 }?.let { rows += "Swap / zRAM" to Fmt.bytes(it) }
        return InfoSection("Memory", rows)
    }

    private fun display(): InfoSection {
        val dm = context.getSystemService(DisplayManager::class.java)
        val d: Display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return InfoSection("Display", emptyList())
        val metrics = context.resources.displayMetrics
        val mode = d.mode
        val w = mode.physicalWidth
        val h = mode.physicalHeight
        val rows = mutableListOf(
            "Resolution" to "$w × $h px",
            "Density" to "${metrics.densityDpi} dpi (scale ${Fmt.number(metrics.density.toDouble())}×)",
            "Refresh rate" to "${Fmt.number(d.refreshRate.toDouble(), 0)} Hz",
            "Supported refresh rates" to d.supportedModes.map { it.refreshRate.toInt() }.distinct().sorted()
                .joinToString(", ") { "$it Hz" },
        )
        if (metrics.xdpi > 0 && metrics.ydpi > 0) {
            val inches = sqrt((w / metrics.xdpi).let { it * it } + (h / metrics.ydpi).let { it * it })
            if (inches in 2f..20f) rows += "Screen size (approx.)" to "${Fmt.number(inches.toDouble(), 1)} in"
        }
        @Suppress("DEPRECATION")
        val hdr = runCatching { d.hdrCapabilities?.supportedHdrTypes }.getOrNull()
        if (hdr != null) {
            rows += "HDR" to if (hdr.isEmpty()) "No" else hdr.joinToString(", ") {
                when (it) {
                    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                    Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                    Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                    4 -> "HDR10+"
                    else -> "Type $it"
                }
            }
        }
        rows += "Wide color gamut" to if (d.isWideColorGamut) "Yes" else "No"
        return InfoSection("Display", rows)
    }

    private fun cameras(): InfoSection {
        val cm = context.getSystemService(CameraManager::class.java) ?: return InfoSection("Cameras", emptyList())
        val rows = runCatching {
            cm.cameraIdList.map { id ->
                val c = cm.getCameraCharacteristics(id)
                val facing = when (c.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_FRONT -> "Front"
                    CameraCharacteristics.LENS_FACING_BACK -> "Back"
                    CameraCharacteristics.LENS_FACING_EXTERNAL -> "External"
                    else -> "Camera"
                }
                val px = c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                val mp = px?.let { it.width.toLong() * it.height / 1_000_000.0 }
                val focal = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                val flash = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val detail = buildList {
                    mp?.let { add("${Fmt.number(it, 1)} MP") }
                    px?.let { add("${it.width}×${it.height}") }
                    focal?.let { add("${Fmt.number(it.toDouble(), 2)} mm") }
                    if (flash) add("flash")
                }.joinToString(", ")
                "$facing camera $id" to detail.ifEmpty { "—" }
            }
        }.getOrDefault(emptyList())
        return InfoSection("Cameras", rows)
    }

    private fun graphics(): InfoSection {
        val pm = context.packageManager
        val am = context.getSystemService(ActivityManager::class.java)
        val rows = mutableListOf<Pair<String, String>>()
        am?.deviceConfigurationInfo?.glEsVersion?.let { rows += "OpenGL ES" to it }
        val vulkan = pm.systemAvailableFeatures.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }
        vulkan?.let {
            val v = it.version
            rows += "Vulkan" to "${v shr 22}.${(v shr 12) and 0x3ff}"
        }
        val features = listOf(
            PackageManager.FEATURE_NFC to "NFC",
            PackageManager.FEATURE_BLUETOOTH_LE to "Bluetooth LE",
            PackageManager.FEATURE_WIFI_DIRECT to "Wi-Fi Direct",
            PackageManager.FEATURE_WIFI_AWARE to "Wi-Fi Aware",
            PackageManager.FEATURE_TELEPHONY to "Mobile network",
            PackageManager.FEATURE_FINGERPRINT to "Fingerprint sensor",
            PackageManager.FEATURE_LOCATION_GPS to "GPS",
            PackageManager.FEATURE_USB_HOST to "USB host (OTG)",
            PackageManager.FEATURE_CAMERA_FLASH to "Camera flash",
            PackageManager.FEATURE_SENSOR_BAROMETER to "Barometer",
            "android.hardware.uwb" to "Ultra-wideband",
            "android.hardware.strongbox_keystore" to "StrongBox secure chip",
        )
        rows += "Hardware" to features.filter { pm.hasSystemFeature(it.first) }.joinToString(", ") { it.second }
            .ifEmpty { "—" }
        rows += "System features declared" to pm.systemAvailableFeatures.count { it.name != null }.toString()
        return InfoSection("Graphics & hardware", rows)
    }

    private fun security(): InfoSection {
        val km = context.getSystemService(KeyguardManager::class.java)
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val cr = context.contentResolver
        val rows = mutableListOf<Pair<String, String>>()
        km?.let { rows += "Screen lock set" to if (it.isDeviceSecure) "Yes" else "No" }
        dpm?.let {
            rows += "Storage encryption" to when (it.storageEncryptionStatus) {
                DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER -> "Active (file-based)"
                DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE,
                DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY -> "Active"
                DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE -> "Off"
                else -> "Unknown"
            }
        }
        val dev = runCatching { Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) }.getOrDefault(0)
        val adb = runCatching { Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) }.getOrDefault(0)
        rows += "Developer options" to if (dev == 1) "On" else "Off"
        rows += "USB debugging" to if (adb == 1) "On" else "Off"
        return InfoSection("Security", rows)
    }

    private fun locale(): InfoSection = InfoSection(
        "Language & region",
        listOf(
            "Language" to Locale.getDefault().displayName,
            "Time zone" to TimeZone.getDefault().id,
        ),
    )

    /** Every system feature string, for the expandable list on the Details tab. */
    fun allFeatures(): List<String> =
        context.packageManager.systemAvailableFeatures.mapNotNull { it.name }.sorted()
}
