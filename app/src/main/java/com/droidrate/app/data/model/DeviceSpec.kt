package com.droidrate.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class DeviceCatalog(
    val schemaVersion: Int = 1,
    val updated: String = "",
    val source: String = "",
    val note: String = "",
    val devices: List<DeviceSpec> = emptyList(),
)

@Serializable
data class DeviceSpec(
    val id: String,
    val brand: String,
    val model: String,
    val aliases: List<String> = emptyList(),
    val codename: String = "",
    val releaseDate: String = "",
    val discontinued: Boolean = false,
    val osUpdatesUntil: String? = null,
    val securityUpdatesUntil: String? = null,
    val osUpdatePolicy: String = "",
    val launchPriceUsd: Int? = null,
    val soc: String = "",
    val cpu: String = "",
    val gpu: String = "",
    val ramGb: Int = 0,
    val ramType: String = "",
    val storageGb: Int = 0,
    val storageType: String = "",
    val expandableStorage: Boolean = false,
    val display: DisplaySpec = DisplaySpec(),
    val camera: CameraSpec = CameraSpec(),
    val battery: BatterySpec = BatterySpec(),
    val connectivity: ConnectivitySpec = ConnectivitySpec(),
    val build: BuildSpec = BuildSpec(),
    val sensors: List<String> = emptyList(),
    val notes: String = "",
) {
    val displayName: String get() = "$brand $model"
}

@Serializable
data class DisplaySpec(
    val sizeInches: Double = 0.0,
    val resolution: String = "",
    val panel: String = "",
    val refreshHz: Int = 0,
    val peakNits: Int = 0,
    val hdr: Boolean = false,
    val protection: String = "",
)

@Serializable
data class CameraSpec(
    val mainMp: Double = 0.0,
    val ultrawideMp: Double = 0.0,
    val telephotoMp: Double = 0.0,
    val telephotoZoom: Double = 0.0,
    val frontMp: Double = 0.0,
    val video: String = "",
    val ois: Boolean = false,
)

@Serializable
data class BatterySpec(
    val capacityMah: Int = 0,
    val wiredW: Int = 0,
    val wirelessW: Double = 0.0,
    val reverseWirelessW: Double = 0.0,
)

@Serializable
data class ConnectivitySpec(
    val network: String = "",
    val wifi: String = "",
    val bluetooth: String = "",
    val nfc: Boolean = false,
    val usb: String = "",
    val satellite: Boolean = false,
)

@Serializable
data class BuildSpec(
    val ipRating: String = "",
    val frame: String = "",
    val back: String = "",
    val weightG: Int = 0,
    val thicknessMm: Double = 0.0,
    val biometrics: String = "",
)

@Serializable
data class SocTierCatalog(
    val schemaVersion: Int = 1,
    val updated: String = "",
    val methodology: String = "",
    val tiers: Map<String, SocTier> = emptyMap(),
    val fallbackTier: SocTier = SocTier(),
)

@Serializable
data class SocTier(
    val year: Int = 0,
    val cpu: Double = 5.0,
    val gpu: Double = 5.0,
    val efficiency: Double = 6.5,
    val tier: String = "Unknown",
)
