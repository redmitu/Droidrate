package com.droidrate.app.data.local

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.view.WindowManager
import com.droidrate.app.data.model.DetectedHardware
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Reads hardware facts available without requesting any dangerous permissions.
 * Droidrate deliberately asks for INTERNET only.
 */
object DeviceHardwareProbe {

    fun probe(context: Context): DetectedHardware {
        val pm = context.packageManager
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val metrics = context.resources.displayMetrics

        val widthPx: Int
        val heightPx: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm?.currentWindowMetrics?.bounds
            widthPx = bounds?.width()?.takeIf { it > 0 } ?: metrics.widthPixels
            heightPx = bounds?.height()?.takeIf { it > 0 } ?: metrics.heightPixels
        } else {
            @Suppress("DEPRECATION")
            val point = android.graphics.Point()
            @Suppress("DEPRECATION")
            wm?.defaultDisplay?.getSize(point)
            widthPx = point.x.takeIf { it > 0 } ?: metrics.widthPixels
            heightPx = point.y.takeIf { it > 0 } ?: metrics.heightPixels
        }
        val diagonalInches = kotlin.math.sqrt(
            (widthPx / metrics.xdpi).toDouble().let { it * it } +
                (heightPx / metrics.ydpi).toDouble().let { it * it }
        )

        val refreshHz = try {
            @Suppress("DEPRECATION")
            val rate = wm?.defaultDisplay?.refreshRate ?: 0f
            rate.roundToInt().takeIf { it in 30..240 }
        } catch (_: Exception) {
            null
        }

        val storageGb = try {
            StatFs(Environment.getDataDirectory().path).totalBytes / (1024L * 1024L * 1024L)
        } catch (_: Exception) {
            0L
        }

        val features = pm.systemAvailableFeatures.mapNotNull { it.name }.toSet()
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val wifiFeatures = buildList {
            if (features.contains(PackageManager.FEATURE_WIFI)) {
                add("Wi-Fi")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && runCatching { wifiManager?.is6GHzBandSupported ?: false }.getOrDefault(false)) {
                    add("Wi-Fi 6E/7 (6 GHz)")
                } else if (runCatching { wifiManager?.is5GHzBandSupported ?: false }.getOrDefault(false)) {
                    add("Wi-Fi 5 GHz")
                }
            }
            if (features.contains(PackageManager.FEATURE_WIFI_AWARE)) add("Wi-Fi Aware")
        }

        val sensors = runCatching {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            sm?.getSensorList(Sensor.TYPE_ALL)?.map { it.name }?.distinct().orEmpty()
        }.getOrDefault(emptyList())

        val cameraCount = runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            cm?.cameraIdList?.size ?: 0
        }.getOrDefault(0)

        val battery = runCatching {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
            bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 1..100 }
        }.getOrDefault(null)

        val cpuMaxFreqMhz = readCpuMaxFreqMhz()
        val cpuArch = readCpuArch()

        val gsi = isGenericGsi()
        return DetectedHardware(
            manufacturer = if (gsi) "AOSP / Generic" else Build.MANUFACTURER.orEmpty(),
            model = if (gsi) "Generic System Image (GSI)" else Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            product = Build.PRODUCT.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            board = Build.BOARD.orEmpty(),
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            apiLevel = Build.VERSION.SDK_INT,
            securityPatchLevel = Build.VERSION.SECURITY_PATCH.orEmpty(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            cpuMaxFreqMhz = cpuMaxFreqMhz,
            cpuArch = cpuArch,
            totalRamMb = memInfo.totalMem / (1024L * 1024L),
            internalStorageGb = storageGb,
            screenSizeInches = if (diagonalInches in 2.0..12.0) diagonalInches else 0.0,
            screenWidthPx = widthPx,
            screenHeightPx = heightPx,
            densityDpi = metrics.densityDpi,
            refreshHz = refreshHz,
            batteryLevelPct = battery,
            cellularGeneration = when {
                features.contains(PackageManager.FEATURE_TELEPHONY) -> "Cellular (5G/4G capability varies by SKU)"
                else -> "Wi-Fi only"
            },
            wifiFeatures = wifiFeatures,
            hasBluetooth = features.contains(PackageManager.FEATURE_BLUETOOTH),
            hasNfc = features.contains(PackageManager.FEATURE_NFC),
            cameraCount = cameraCount,
            sensors = sensors,
            featureFlags = features.filter { it.contains("camera", true) || it.contains("usb", true) || it.contains("fingerprint", true) }.take(30),
            isEmulator = isEmulator(),
            isGenericGsi = gsi,
        )
    }

    private fun readCpuMaxFreqMhz(): Int {
        val paths = listOf(
            "/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq",
            "/sys/devices/system/cpu/cpufreq/all_cpus/cpuinfo_max_freq",
        )
        for (path in paths) {
            val khz = runCatching { File(path).readText().trim().toIntOrNull() }.getOrNull() ?: continue
            if (khz > 0) return khz / 1000
        }
        return 0
    }

    private fun readCpuArch(): String {
        val text = runCatching { File("/proc/cpuinfo").readText() }.getOrDefault("")
        val hardware = Regex("(?m)^Hardware\\s*:\\s*(.+)$").find(text)?.groupValues?.get(1)?.trim()
        val processor = Regex("(?m)^Processor\\s*:\\s*(.+)$").find(text)?.groupValues?.get(1)?.trim()
        return (hardware ?: processor ?: System.getProperty("os.arch") ?: "").take(120)
    }

    private fun isGenericGsi(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase(Locale.US)
        val model = Build.MODEL.lowercase(Locale.US)
        val product = Build.PRODUCT.lowercase(Locale.US)
        val brand = Build.BRAND.lowercase(Locale.US)
        val device = Build.DEVICE.lowercase(Locale.US)
        val tags = Build.TAGS.lowercase(Locale.US)
        val genericNames = listOf("trebledroid", "aosp", "phh", "gsi", "mainline", "lineage_gsi", "generic_system")
        val haystack = listOf(fingerprint, model, product, brand, device)
        val looksGeneric = haystack.any { value -> genericNames.any { value.contains(it) } }
        val trebleName = model.contains("treble") || product.contains("treble") || device.contains("treble")
        val aospClaim = (fingerprint.contains(":userdebug/") || tags.contains("test-keys")) &&
            (brand in setOf("generic", "mainline", "android") || model == "mainline")
        return looksGeneric || trebleName || aospClaim
    }

    private fun isEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase(Locale.US)
        val model = Build.MODEL.lowercase(Locale.US)
        val manufacturer = Build.MANUFACTURER.lowercase(Locale.US)
        return fingerprint.startsWith("generic") || fingerprint.contains("vbox") ||
            manufacturer.contains("genymotion") || model.contains("emulator") ||
            model.contains("android sdk") || Build.HARDWARE.contains("goldfish") ||
            Build.HARDWARE.contains("ranchu")
    }
}
