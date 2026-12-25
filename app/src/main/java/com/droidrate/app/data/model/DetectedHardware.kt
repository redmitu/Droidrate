package com.droidrate.app.data.model

/**
 * Live readings gathered directly from the Android OS on the running device.
 * These are used both as a fallback when a phone is not in the online catalog
 * and as a cross-check against catalog specifications.
 */
data class DetectedHardware(
    val manufacturer: String = "",
    val model: String = "",
    val device: String = "",
    val product: String = "",
    val hardware: String = "",
    val board: String = "",
    val androidVersion: String = "",
    val apiLevel: Int = 0,
    val securityPatchLevel: String = "",
    val cpuCores: Int = 0,
    val cpuMaxFreqMhz: Int = 0,
    val cpuArch: String = "",
    val totalRamMb: Long = 0,
    val internalStorageGb: Long = 0,
    val screenSizeInches: Double = 0.0,
    val screenWidthPx: Int = 0,
    val screenHeightPx: Int = 0,
    val densityDpi: Int = 0,
    val refreshHz: Int? = null,
    val batteryCapacityMah: Int? = null,
    val batteryLevelPct: Int? = null,
    val cellularGeneration: String = "",
    val wifiFeatures: List<String> = emptyList(),
    val hasBluetooth: Boolean = false,
    val hasNfc: Boolean = false,
    val cameraCount: Int = 0,
    val sensors: List<String> = emptyList(),
    val featureFlags: List<String> = emptyList(),
    val isEmulator: Boolean = false,
    val isGenericGsi: Boolean = false,
)
