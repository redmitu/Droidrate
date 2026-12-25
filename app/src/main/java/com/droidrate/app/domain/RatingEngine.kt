package com.droidrate.app.domain

import com.droidrate.app.data.model.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.round

/**
 * Transparent, deterministic 0.0–10.0 rating engine.
 *
 * Every category score is the weighted mean of its individual option scores,
 * so the UI can show exactly how each hardware / support attribute contributed
 * to the final number. Weights are documented in docs/SCORING.md.
 */
object RatingEngine {

    object Weights {
        const val PERFORMANCE = 18.0
        const val MEMORY = 8.0
        const val STORAGE = 6.0
        const val DISPLAY = 12.0
        const val CAMERA = 12.0
        const val BATTERY = 10.0
        const val CONNECTIVITY = 8.0
        const val BUILD = 6.0
        const val SOFTWARE = 12.0
        const val LONGEVITY = 8.0
        const val TOTAL = 100.0
        const val HARDWARE_TOTAL = PERFORMANCE + MEMORY + STORAGE + DISPLAY + CAMERA + BATTERY + CONNECTIVITY + BUILD
    }

    private class CategoryBuilder(
        private val id: String,
        private val title: String,
        private val weightPercent: Double,
        private val summary: String,
    ) {
        val options = mutableListOf<OptionScore>()

        fun add(
            id: String,
            label: String,
            value: String,
            score: Double,
            weight: Double,
            explanation: String,
            source: OptionSource,
        ) {
            options += OptionScore(
                id = "${this.id}.$id",
                label = label,
                value = value,
                score = round1(score.coerceIn(0.0, 10.0)),
                weightInCategory = weight,
                explanation = explanation,
                source = source,
            )
        }

        fun build(): Pair<CategoryScore, List<OptionScore>> {
            val totalWeight = options.sumOf { it.weightInCategory }.coerceAtLeast(0.0001)
            val score = options.sumOf { it.score * it.weightInCategory } / totalWeight
            val details = options.joinToString(" · ") { "${it.label}: ${round1(it.score)}/10" }
            return CategoryScore(
                id = id,
                title = title,
                score = round1(score),
                weightPercent = weightPercent,
                summary = summary,
                details = details,
            ) to options
        }
    }

    fun rate(
        spec: DeviceSpec?,
        detected: DetectedHardware?,
        socCatalog: SocTierCatalog = SocTierCatalog(),
        nowMillis: Long = System.currentTimeMillis(),
        matchedBy: String = "Catalog lookup",
        wikipediaSummary: String? = null,
    ): RatingResult {
        val support = computeSupport(spec, detected, nowMillis)
        val soc = resolveSoc(spec, detected, socCatalog)

        val categories = mutableListOf<CategoryScore>()
        val options = mutableListOf<OptionScore>()

        fun register(builder: CategoryBuilder) {
            val (category, opts) = builder.build()
            categories += category
            options += opts
        }

        register(performanceCategory(spec, detected, soc))
        register(memoryCategory(spec, detected))
        register(storageCategory(spec))
        register(displayCategory(spec, detected))
        register(cameraCategory(spec, detected))
        register(batteryCategory(spec, detected))
        register(connectivityCategory(spec, detected))
        register(buildCategory(spec, detected))

        val hardwareScore = round1(
            categories.take(8).sumOf { it.score * it.weightPercent } / Weights.HARDWARE_TOTAL
        )

        register(softwareCategory(spec, detected, support, nowMillis))
        register(longevityCategory(spec, support, nowMillis))

        val uncappedScore = round1(categories.sumOf { it.score * it.weightPercent } / Weights.TOTAL)
        val supportCeiling = when (support.securityUpdates) {
            SupportState.ENDED -> 3.9
            SupportState.UNKNOWN -> if (support.osUpdates == SupportState.ENDED) 5.4 else 10.0
            SupportState.ACTIVE -> if (support.osUpdates == SupportState.ENDED) 6.9 else 10.0
        }
        val overallScore = min(uncappedScore, supportCeiling)
        val supportAdjustment = round1(overallScore - hardwareScore)

        val warnings = buildList {
            if (support.securityUpdates == SupportState.ENDED) {
                add("Security updates have ended — unsupported for modern threats")
                if (overallScore < uncappedScore) {
                    add("Final score capped at ${fmt(supportCeiling)}/10 because security updates have ended")
                }
            } else if (support.securityUpdates == SupportState.UNKNOWN) {
                add("Security update status could not be confirmed online")
            }
            if (support.osUpdates == SupportState.ENDED) {
                add("OS upgrades have ended — no new Android versions")
                if (support.securityUpdates == SupportState.ACTIVE && overallScore < uncappedScore) {
                    add("Final score capped at ${fmt(supportCeiling)}/10 because OS upgrades have ended")
                }
            }
            if (support.discontinued) {
                add("Discontinued — no longer sold new by the manufacturer")
            }
            if (detected?.isEmulator == true) {
                add("Detected an emulator; hardware readings may be virtual")
            }
            if (detected?.isGenericGsi == true) {
                add("Generic GSI / TrebleDroid / AOSP build detected — no real phone model name can be identified")
            }
            if (spec == null) {
                add("Device not found in the online catalog — scored from on-device readings only")
            }
        }

        val confidence = when {
            spec != null && matchedBy.contains("Exact", ignoreCase = true) -> 0.97
            spec != null -> 0.78
            detected != null && detected.totalRamMb > 0 -> 0.48
            else -> 0.25
        }

        val highlights = options
            .filter { it.score >= 9.0 }
            .sortedByDescending { it.score }
            .take(3)
            .map { "${it.label}: ${it.value.ifBlank { "${round1(it.score)}/10" }}" }
            .ifEmpty { listOf("Rating based on ${options.size} individually scored hardware and support options") }

        return RatingResult(
            device = spec,
            detected = detected,
            overallScore = overallScore,
            hardwareScore = hardwareScore,
            supportAdjustment = supportAdjustment,
            tier = RatingTier.from(overallScore),
            support = support,
            categories = categories,
            options = options,
            highlights = highlights,
            warnings = warnings,
            confidence = confidence,
            matchedBy = matchedBy,
            wikipediaSummary = wikipediaSummary,
        )
    }

    // -------------------------------------------------------------------------
    // Support & lifecycle status
    // -------------------------------------------------------------------------

    fun computeSupport(spec: DeviceSpec?, detected: DetectedHardware?, nowMillis: Long): SupportStatus {
        val now = calendar(nowMillis)
        val osUntil = spec?.osUpdatesUntil?.takeIf { it.isNotBlank() }
        val secUntil = spec?.securityUpdatesUntil?.takeIf { it.isNotBlank() }
        val osDate = parseDate(osUntil)
        val secDate = parseDate(secUntil)

        val osState = when {
            osDate != null -> if (!osDate.before(now)) SupportState.ACTIVE else SupportState.ENDED
            detected != null && detected.apiLevel >= 34 -> SupportState.ACTIVE
            detected != null && detected.securityPatchLevel.isNotBlank() -> {
                val patch = parseDate(detected.securityPatchLevel)
                if (patch != null && monthsBetween(patch, now) <= 15) SupportState.UNKNOWN else SupportState.ENDED
            }
            else -> SupportState.UNKNOWN
        }
        val secState = when {
            secDate != null -> if (!secDate.before(now)) SupportState.ACTIVE else SupportState.ENDED
            detected != null && detected.securityPatchLevel.isNotBlank() -> {
                val patch = parseDate(detected.securityPatchLevel)
                when {
                    patch == null -> SupportState.UNKNOWN
                    monthsBetween(patch, now) <= 12 -> SupportState.ACTIVE
                    monthsBetween(patch, now) <= 24 -> SupportState.UNKNOWN
                    else -> SupportState.ENDED
                }
            }
            else -> SupportState.UNKNOWN
        }

        // If policy says support ended, treat it as authoritative over patch recency.
        val policyEnded = spec?.osUpdatePolicy?.contains("ended", ignoreCase = true) == true
        val finalOs = if (policyEnded && osDate == null) SupportState.ENDED else osState
        val finalSec = if (policyEnded && secDate == null) SupportState.ENDED else secState

        return SupportStatus(
            discontinued = spec?.discontinued ?: false,
            osUpdates = finalOs,
            osUpdatesUntil = osUntil,
            securityUpdates = finalSec,
            securityUpdatesUntil = secUntil,
            policy = spec?.osUpdatePolicy.orEmpty(),
        )
    }

    private fun resolveSoc(
        spec: DeviceSpec?,
        detected: DetectedHardware?,
        socCatalog: SocTierCatalog,
    ): SocTier {
        val name = spec?.soc?.takeIf { it.isNotBlank() }
        if (name != null) {
            val exact = socCatalog.tiers[name]
            if (exact != null) return exact
            val fuzzy = socCatalog.tiers.entries.firstOrNull { (key, _) ->
                key.contains(name, ignoreCase = true) || name.contains(key, ignoreCase = true)
            }
            if (fuzzy != null) return fuzzy.value
        }
        // Fallback estimate from detected CPU cores / frequency.
        val cores = detected?.cpuCores ?: 0
        val mhz = detected?.cpuMaxFreqMhz ?: 0
        val estimate = when {
            mhz >= 3400 && cores >= 8 -> 9.2
            mhz >= 3000 && cores >= 8 -> 8.4
            mhz >= 2600 && cores >= 8 -> 7.1
            mhz >= 2200 && cores >= 8 -> 5.7
            mhz >= 2000 -> 4.3
            mhz > 0 -> 3.0
            else -> 5.0
        }
        return SocTier(
            year = 0,
            cpu = estimate,
            gpu = estimate * 0.95,
            efficiency = 6.5,
            tier = "Estimated",
        )
    }

    // -------------------------------------------------------------------------
    // Category scorers — every value becomes a visible OptionScore
    // -------------------------------------------------------------------------

    private fun performanceCategory(
        spec: DeviceSpec?, detected: DetectedHardware?, soc: SocTier,
    ): CategoryBuilder = CategoryBuilder("performance", "Performance", Weights.PERFORMANCE, "Processor, graphics and efficiency").apply {
        val fromCatalog = spec?.soc?.isNotBlank() == true
        val src = if (fromCatalog) OptionSource.CATALOG else OptionSource.DEVICE
        val cpuDetail = spec?.cpu?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(
                detected?.cpuCores?.takeIf { it > 0 }?.let { "$it cores" },
                detected?.cpuMaxFreqMhz?.takeIf { it > 0 }?.let { "up to ${it / 1000.0} GHz" },
                detected?.cpuArch?.takeIf { it.isNotBlank() },
            ).joinToString(", ")
        add("cpu", "Processor / CPU", spec?.soc ?: cpuDetail.ifBlank { "Unknown" }, soc.cpu, 0.45,
            "Relative CPU class based on ${soc.tier} SoC tier (${soc.year.takeIf { it > 0 }?.let { "$it" } ?: "estimated"})", src)
        add("gpu", "Graphics / GPU", spec?.gpu?.takeIf { it.isNotBlank() } ?: "Integrated ${soc.tier}", soc.gpu, 0.40,
            "Relative GPU tier for gaming and UI rendering", if (spec?.gpu?.isNotBlank() == true) OptionSource.CATALOG else OptionSource.ESTIMATE)
        add("efficiency", "Power Efficiency", "${soc.tier}", soc.efficiency, 0.15,
            "Process node and architecture efficiency affecting heat and battery life", OptionSource.ESTIMATE)
    }

    private fun memoryCategory(spec: DeviceSpec?, detected: DetectedHardware?): CategoryBuilder =
        CategoryBuilder("memory", "Memory (RAM)", Weights.MEMORY, "Capacity and memory generation").apply {
            val ramGb = spec?.ramGb?.takeIf { it > 0 }?.toDouble()
                ?: detected?.totalRamMb?.let { it / 1024.0 }
                ?: 0.0
            val ramScore = when {
                ramGb <= 0 -> 4.0
                ramGb >= 16 -> 10.0
                ramGb >= 12 -> 9.2
                ramGb >= 8 -> 7.8
                ramGb >= 6 -> 6.0
                ramGb >= 4 -> 4.3
                else -> 2.5
            }
            val ramType = spec?.ramType?.takeIf { it.isNotBlank() }
            val typeScore = when {
                ramType == null -> ramScore
                ramType.contains("5X", true) -> 10.0
                ramType.contains("5", true) -> 8.8
                ramType.contains("4X", true) -> 6.8
                ramType.contains("4", true) -> 5.2
                ramType.contains("3", true) -> 3.5
                else -> 5.5
            }
            add("capacity", "RAM Capacity", if (ramGb > 0) "${fmt(ramGb)} GB" else "Unknown", ramScore, 0.70,
                "Multitasking headroom and app survival", if (spec != null) OptionSource.CATALOG else OptionSource.DEVICE)
            add("type", "RAM Type", ramType ?: "Not reported", typeScore, 0.30,
                "Memory bandwidth and power efficiency", if (ramType != null) OptionSource.CATALOG else OptionSource.ESTIMATE)
        }

    private fun storageCategory(spec: DeviceSpec?): CategoryBuilder =
        CategoryBuilder("storage", "Storage", Weights.STORAGE, "Capacity, speed and expandability").apply {
            val gb = spec?.storageGb ?: 0
            val capScore = when {
                gb >= 1024 -> 10.0
                gb >= 512 -> 9.2
                gb >= 256 -> 8.0
                gb >= 128 -> 6.5
                gb >= 64 -> 4.6
                gb > 0 -> 3.0
                else -> 4.0
            }
            val type = spec?.storageType.orEmpty()
            val speedScore = when {
                type.contains("4.1", true) || type.contains("4.0", true) -> 10.0
                type.contains("3.1", true) -> 8.5
                type.contains("3.0", true) -> 7.4
                type.contains("2.2", true) -> 5.5
                type.contains("2.1", true) -> 4.5
                type.contains("emmc", true) -> 3.0
                type.isBlank() -> 5.5
                else -> 6.0
            }
            val expandScore = if (spec?.expandableStorage == true) 9.5 else 5.0
            add("capacity", "Storage Capacity", if (gb > 0) "$gb GB" else "Unknown", capScore, 0.45,
                "Space for apps, photos and offline media", OptionSource.CATALOG)
            add("speed", "Storage Type / Speed", type.ifBlank { "Not reported" }, speedScore, 0.45,
                "App launch, file copy and recording performance", OptionSource.CATALOG)
            add("expandable", "Expandable Storage", if (spec?.expandableStorage == true) "microSD supported" else "Not supported",
                expandScore, 0.10, "Ability to add removable storage", OptionSource.CATALOG)
        }

    private fun displayCategory(spec: DeviceSpec?, detected: DetectedHardware?): CategoryBuilder =
        CategoryBuilder("display", "Display", Weights.DISPLAY, "Panel, smoothness, brightness and durability").apply {
            val d = spec?.display
            val panel = d?.panel?.takeIf { it.isNotBlank() } ?: "Unknown panel"
            val panelScore = when {
                panel.contains("ltpo", true) && panel.contains("amoled", true) -> 10.0
                panel.contains("ltpo", true) && panel.contains("oled", true) -> 9.8
                panel.contains("amoled", true) -> 9.0
                panel.contains("oled", true) -> 8.8
                panel.contains("lcd", true) || panel.contains("pls", true) -> 5.6
                else -> 6.0
            }
            val refresh = d?.refreshHz?.takeIf { it > 0 } ?: detected?.refreshHz ?: 60
            val refreshScore = when {
                refresh >= 165 -> 10.0
                refresh >= 144 -> 9.7
                refresh >= 120 -> 9.2
                refresh >= 90 -> 6.8
                else -> 4.2
            }
            val nits = d?.peakNits ?: 0
            val brightScore = when {
                nits >= 4000 -> 10.0
                nits >= 2800 -> 9.5
                nits >= 2000 -> 8.6
                nits >= 1400 -> 7.2
                nits >= 1000 -> 6.0
                nits >= 700 -> 4.6
                nits > 0 -> 3.5
                else -> 5.5
            }
            val size = d?.sizeInches?.takeIf { it > 0 } ?: detected?.screenSizeInches ?: 0.0
            val sizeScore = when {
                size <= 0 -> 6.0
                size in 6.2..6.9 -> 10.0
                size in 5.8..7.2 -> 9.0
                size > 7.2 -> 8.4 // large / foldable canvas, less one-handed
                else -> 7.0
            }
            val protection = d?.protection.orEmpty()
            val glassScore = when {
                protection.contains("victus 3", true) || protection.contains("victus 2", true) -> 10.0
                protection.contains("victus", true) || protection.contains("ceramic", true) -> 9.0
                protection.contains("gorilla glass 7", true) || protection.contains("gorilla glass 6", true) -> 7.8
                protection.contains("gorilla glass 5", true) -> 7.0
                protection.contains("gorilla glass 3", true) -> 5.0
                protection.isBlank() -> 4.0
                else -> 6.0
            }
            val hdrScore = if (d == null) 6.0 else if (d.hdr) 10.0 else 4.0
            val res = d?.resolution?.takeIf { it.isNotBlank() }
                ?: listOfNotNull(detected?.screenWidthPx?.takeIf { it > 0 }, detected?.screenHeightPx?.takeIf { it > 0 })
                    .joinToString("x").ifBlank { "Unknown" }

            add("panel", "Panel Technology", panel, panelScore, 0.25,
                "Contrast, blacks and color quality", if (d != null) OptionSource.CATALOG else OptionSource.DEVICE)
            add("refresh", "Refresh Rate", "$refresh Hz", refreshScore, 0.22,
                "Scrolling and animation smoothness", if (d != null) OptionSource.CATALOG else OptionSource.DEVICE)
            add("brightness", "Peak Brightness", if (nits > 0) "$nits nits" else "Not reported", brightScore, 0.20,
                "Outdoor visibility and HDR impact", OptionSource.CATALOG)
            add("hdr", "HDR Support", if (d == null) "Unknown" else if (d.hdr) "Yes" else "No", hdrScore, 0.10,
                "High dynamic range video and content", OptionSource.CATALOG)
            add("size", "Screen Size", if (size > 0) "${fmt(size)} in ($res)" else res, sizeScore, 0.11,
                "Balance between media canvas and ergonomics", OptionSource.CATALOG)
            add("protection", "Glass Protection", protection.ifBlank { "Not reported" }, glassScore, 0.12,
                "Drop and scratch resistance", OptionSource.CATALOG)
        }

    private fun cameraCategory(spec: DeviceSpec?, detected: DetectedHardware?): CategoryBuilder =
        CategoryBuilder("camera", "Camera System", Weights.CAMERA, "Main, ultrawide, telephoto, selfie and video").apply {
            val c = spec?.camera
            val main = c?.mainMp ?: 0.0
            val mainScore = when {
                main >= 200 -> 9.6
                main >= 50 -> 9.2
                main >= 64 -> 8.9
                main >= 48 -> 8.7
                main >= 12 -> 7.0
                main > 0 -> 5.0
                else -> 5.5
            }
            val ultra = c?.ultrawideMp ?: 0.0
            val ultraScore = when {
                ultra >= 50 -> 9.7
                ultra >= 48 -> 9.4
                ultra >= 16 -> 7.8
                ultra >= 12 -> 7.2
                ultra > 0 -> 5.0
                else -> 1.5
            }
            val tele = c?.telephotoMp ?: 0.0
            val zoom = c?.telephotoZoom ?: 0.0
            val teleScore = when {
                tele >= 100 -> 10.0
                tele >= 48 && zoom >= 3 -> 9.5
                tele >= 48 -> 9.0
                tele >= 10 && zoom >= 3 -> 8.2
                tele > 0 -> 6.8
                else -> 1.5
            }
            val front = c?.frontMp ?: 0.0
            val frontScore = when {
                front >= 50 -> 9.8
                front >= 32 -> 9.0
                front >= 16 -> 7.8
                front >= 10 -> 6.8
                front > 0 -> 5.2
                else -> 5.0
            }
            val video = c?.video.orEmpty()
            val videoScore = when {
                video.contains("8k", true) -> 10.0
                video.contains("4k/120", true) -> 9.8
                video.contains("4k/60", true) -> 9.2
                video.contains("4k", true) -> 7.6
                video.isBlank() -> 6.0
                else -> 5.5
            }
            val oisScore = when (c?.ois) {
                true -> 10.0
                false -> 4.0
                null -> 6.0
            }
            val camCount = detected?.cameraCount?.takeIf { it > 0 }
            add("main", "Main Camera", if (main > 0) "${fmt(main)} MP" else "Not reported", mainScore, 0.30,
                "Primary sensor resolution class (heuristic; sensor size also matters)", OptionSource.CATALOG)
            add("ultrawide", "Ultra-wide Camera", if (ultra > 0) "${fmt(ultra)} MP" else "None", ultraScore, 0.15,
                "Wide-angle and close-up versatility", OptionSource.CATALOG)
            add("telephoto", "Telephoto / Zoom", if (tele > 0) "${fmt(tele)} MP · ${fmt(zoom)}x" else "None",
                teleScore, 0.20, "Optical zoom reach and portrait quality", OptionSource.CATALOG)
            add("front", "Front Camera", if (front > 0) "${fmt(front)} MP" else "Not reported", frontScore, 0.10,
                "Selfies and video calls", OptionSource.CATALOG)
            add("video", "Video Recording", video.ifBlank { "Not reported" }, videoScore, 0.15,
                "Maximum resolution and frame rate", OptionSource.CATALOG)
            add("ois", "Optical Stabilization", if (c?.ois == true) "Yes" else if (c == null) "Unknown" else "No",
                oisScore, 0.10, "Steadier photos and video in low light", OptionSource.CATALOG)
            if (camCount != null && c == null) {
                add("count", "Detected Cameras", "$camCount cameras", min(10.0, camCount * 3.0), 0.25,
                    "Hardware-reported camera count", OptionSource.DEVICE)
            }
        }

    private fun batteryCategory(spec: DeviceSpec?, detected: DetectedHardware?): CategoryBuilder =
        CategoryBuilder("battery", "Battery & Charging", Weights.BATTERY, "Capacity, wired, wireless and reverse charging").apply {
            val b = spec?.battery
            val mah = b?.capacityMah?.takeIf { it > 0 } ?: detected?.batteryCapacityMah ?: 0
            val capScore = when {
                mah >= 6500 -> 10.0
                mah >= 5500 -> 9.4
                mah >= 4800 -> 8.5
                mah >= 4200 -> 7.2
                mah >= 3500 -> 5.4
                mah > 0 -> 3.5
                else -> 6.0
            }
            val wired = b?.wiredW ?: 0
            val wiredScore = when {
                wired >= 100 -> 10.0
                wired >= 80 -> 9.4
                wired >= 65 -> 8.8
                wired >= 45 -> 8.0
                wired >= 30 -> 6.6
                wired >= 18 -> 5.0
                wired > 0 -> 3.5
                else -> 5.0
            }
            val wireless = b?.wirelessW ?: 0.0
            val wirelessScore = when {
                wireless >= 50 -> 10.0
                wireless >= 25 -> 9.2
                wireless >= 15 -> 8.0
                wireless >= 7 -> 6.3
                wireless > 0 -> 5.0
                else -> 1.5
            }
            val reverse = b?.reverseWirelessW ?: 0.0
            val reverseScore = when {
                reverse >= 10 -> 10.0
                reverse >= 5 -> 8.0
                reverse > 0 -> 6.0
                else -> 2.0
            }
            add("capacity", "Battery Capacity", if (mah > 0) "$mah mAh" else "Not reported", capScore, 0.45,
                "Screen-on time and endurance", if (b != null) OptionSource.CATALOG else OptionSource.DEVICE)
            add("wired", "Wired Charging", if (wired > 0) "$wired W" else "Not reported", wiredScore, 0.30,
                "Time to recharge from empty", OptionSource.CATALOG)
            add("wireless", "Wireless Charging", if (wireless > 0) "$wireless W" else "Not supported",
                wirelessScore, 0.15, "Dock and pad charging convenience", OptionSource.CATALOG)
            add("reverse", "Reverse Wireless Charging", if (reverse > 0) "$reverse W" else "Not supported",
                reverseScore, 0.10, "Charge earbuds or accessories from the phone", OptionSource.CATALOG)
        }

    private fun connectivityCategory(spec: DeviceSpec?, detected: DetectedHardware?): CategoryBuilder =
        CategoryBuilder("connectivity", "Connectivity", Weights.CONNECTIVITY, "Cellular, Wi-Fi, Bluetooth, NFC and ports").apply {
            val cn = spec?.connectivity
            val network = cn?.network?.takeIf { it.isNotBlank() } ?: detected?.cellularGeneration ?: ""
            val netScore = when {
                network.contains("5g", true) -> 10.0
                network.contains("4g", true) || network.contains("lte", true) -> 6.5
                network.contains("3g", true) -> 3.0
                else -> 6.0
            }
            val wifi = cn?.wifi?.takeIf { it.isNotBlank() }
                ?: detected?.wifiFeatures?.firstOrNull { it.contains("wi-fi", true) || it.contains("wifi", true) }
                ?: ""
            val wifiScore = when {
                wifi.contains("7", true) -> 10.0
                wifi.contains("6e", true) -> 9.3
                wifi.contains("6", true) -> 8.4
                wifi.contains("5", true) -> 6.2
                wifi.contains("4", true) -> 4.5
                else -> 6.0
            }
            val bt = cn?.bluetooth ?: ""
            val btScore = when {
                bt.startsWith("5.4") -> 10.0
                bt.startsWith("5.3") -> 9.3
                bt.startsWith("5.2") -> 8.6
                bt.startsWith("5.1") -> 8.0
                bt.startsWith("5.0") -> 7.4
                bt.isBlank() -> if (detected?.hasBluetooth == true) 7.0 else 2.0
                else -> 6.0
            }
            val nfc = cn?.nfc ?: detected?.hasNfc
            val nfcScore = when (nfc) {
                true -> 10.0
                false -> 3.0
                null -> 5.0
            }
            val usb = cn?.usb.orEmpty()
            val usbScore = when {
                usb.contains("3.2", true) || usb.contains("4", true) -> 10.0
                usb.contains("3.1", true) -> 9.2
                usb.contains("3.0", true) -> 8.4
                usb.contains("2.0", true) -> 5.5
                usb.isBlank() -> 6.0
                else -> 7.0
            }
            val satScore = if (cn?.satellite == true) 10.0 else 6.0
            add("network", "Cellular", network.ifBlank { "Unknown" }, netScore, 0.25,
                "Mobile data generation and band support", if (cn != null) OptionSource.CATALOG else OptionSource.DEVICE)
            add("wifi", "Wi-Fi", wifi.ifBlank { "Not reported" }, wifiScore, 0.25,
                "Wireless LAN throughput and latency", OptionSource.CATALOG)
            add("bluetooth", "Bluetooth", bt.ifBlank { if (detected?.hasBluetooth == true) "Supported" else "Unknown" },
                btScore, 0.15, "Audio codecs, peripherals and reliability", OptionSource.CATALOG)
            add("nfc", "NFC", when (nfc) { true -> "Yes (contactless payments)"; false -> "No"; null -> "Unknown" },
                nfcScore, 0.15, "Tap-to-pay and quick pairing", OptionSource.CATALOG)
            add("usb", "USB Port", usb.ifBlank { "Not reported" }, usbScore, 0.15,
                "Wired data transfer speed and DisplayPort support", OptionSource.CATALOG)
            add("satellite", "Satellite Connectivity", if (cn?.satellite == true) "Available" else "Not available",
                satScore, 0.05, "Emergency messaging outside cellular coverage", OptionSource.CATALOG)
        }

    private fun buildCategory(spec: DeviceSpec?, detected: DetectedHardware?): CategoryBuilder =
        CategoryBuilder("build", "Build & Sensors", Weights.BUILD, "Water resistance, biometrics, sensors and ergonomics").apply {
            val b = spec?.build
            val ip = b?.ipRating?.takeIf { it.isNotBlank() } ?: "Not rated"
            val ipScore = when {
                ip.contains("69", true) -> 10.0
                ip.contains("68", true) -> 9.5
                ip.contains("67", true) -> 8.8
                ip.contains("66", true) -> 8.0
                ip.contains("65", true) || ip.contains("64", true) || ip.contains("54", true) -> 6.2
                ip.contains("52", true) -> 4.5
                else -> 2.5
            }
            val bio = b?.biometrics?.takeIf { it.isNotBlank() } ?: "Not reported"
            val bioScore = when {
                bio.contains("ultrasonic", true) -> 10.0
                bio.contains("optical", true) || bio.contains("under-display", true) -> 8.5
                bio.contains("side", true) -> 6.8
                bio.contains("face", true) -> 6.5
                bio.isBlank() -> 5.0
                else -> 7.0
            }
            val sensorList = spec?.sensors?.takeIf { it.isNotEmpty() } ?: detected?.sensors.orEmpty()
            val sensorScore = when {
                sensorList.size >= 8 -> 10.0
                sensorList.size >= 6 -> 8.3
                sensorList.size >= 4 -> 6.5
                sensorList.isNotEmpty() -> 4.5
                else -> 5.0
            }
            val materials = listOfNotNull(b?.frame, b?.back).joinToString(" / ").ifBlank { "Not reported" }
            val materialScore = when {
                materials.contains("glass", true) && materials.contains("aluminum", true) -> 9.6
                materials.contains("titanium", true) -> 9.8
                materials.contains("aluminum", true) -> 8.0
                materials.contains("plastic", true) || materials.contains("polycarbonate", true) -> 5.5
                else -> 6.5
            }
            val weight = b?.weightG ?: 0
            val weightScore = when {
                weight <= 0 -> 7.0
                weight <= 185 -> 10.0
                weight <= 205 -> 8.8
                weight <= 225 -> 7.2
                weight <= 245 -> 5.5
                else -> 4.0
            }
            add("ip", "Water / Dust Resistance", ip, ipScore, 0.25,
                "Ingress protection rating", OptionSource.CATALOG)
            add("biometrics", "Biometrics", bio, bioScore, 0.25,
                "Fingerprint / face unlock speed and security", OptionSource.CATALOG)
            add("sensors", "Sensors", if (sensorList.isNotEmpty()) "${sensorList.size} reported" else "Not reported",
                sensorScore, 0.20, "Accelerometer, gyro, barometer, compass and more", OptionSource.CATALOG)
            add("materials", "Frame & Back", materials, materialScore, 0.15,
                "Premium materials and in-hand feel", OptionSource.CATALOG)
            add("ergonomics", "Weight", if (weight > 0) "${weight} g" else "Not reported", weightScore, 0.15,
                "Comfort during extended one-handed use", OptionSource.CATALOG)
        }

    private fun softwareCategory(
        spec: DeviceSpec?, detected: DetectedHardware?, support: SupportStatus, nowMillis: Long,
    ): CategoryBuilder = CategoryBuilder("software", "Software & Security", Weights.SOFTWARE, "OS upgrades, security patches and update policy").apply {
        val stateScore = { state: SupportState ->
            when (state) {
                SupportState.ACTIVE -> 10.0
                SupportState.UNKNOWN -> 5.0
                SupportState.ENDED -> 1.5
            }
        }
        val policyYears = policyYears(support.policy)
        val policyScore = when {
            policyYears >= 7 -> 10.0
            policyYears >= 6 -> 9.2
            policyYears >= 5 -> 8.3
            policyYears >= 4 -> 6.8
            policyYears >= 3 -> 5.2
            policyYears > 0 -> 3.2
            else -> 5.0
        }
        val patch = detected?.securityPatchLevel?.takeIf { it.isNotBlank() }
        val patchMonths = patch?.let { parseDate(it)?.let { d -> monthsBetween(d, calendar(nowMillis)) } }
        val patchScore = when {
            patchMonths == null -> 5.0
            patchMonths <= 3 -> 10.0
            patchMonths <= 6 -> 8.5
            patchMonths <= 12 -> 6.0
            patchMonths <= 24 -> 3.0
            else -> 1.0
        }
        val api = detected?.apiLevel ?: 0
        val osScore = when {
            api >= 36 -> 10.0
            api >= 35 -> 9.4
            api >= 34 -> 8.6
            api >= 33 -> 7.4
            api >= 31 -> 6.0
            api >= 29 -> 4.6
            else -> 3.0
        }
        add("osUpdates", "OS Updates", support.osUpdatesUntil?.let { "Until $it" }
            ?: when (support.osUpdates) { SupportState.ACTIVE -> "Active"; SupportState.ENDED -> "Ended"; else -> "Unknown" },
            stateScore(support.osUpdates), 0.30, "Whether Android version upgrades are still delivered", OptionSource.POLICY)
        add("securityUpdates", "Security Updates", support.securityUpdatesUntil?.let { "Until $it" }
            ?: when (support.securityUpdates) { SupportState.ACTIVE -> "Active"; SupportState.ENDED -> "Ended"; else -> "Unknown" },
            stateScore(support.securityUpdates), 0.30, "Critical vulnerability patches are the most important longevity signal", OptionSource.POLICY)
        add("patchLevel", "Installed Patch Level", patch ?: "Not reported", patchScore, 0.15,
            "Freshness of the security patch currently installed on the device", OptionSource.DEVICE)
        add("policy", "Update Policy", support.policy.ifBlank { "Not published" }, policyScore, 0.15,
            "Manufacturer's published OS and security commitment", OptionSource.POLICY)
        add("androidVersion", "Android Version", detected?.androidVersion?.takeIf { it.isNotBlank() } ?: "Unknown",
            osScore, 0.10, "Current OS generation running on the phone", OptionSource.DEVICE)
    }

    private fun longevityCategory(
        spec: DeviceSpec?, support: SupportStatus, nowMillis: Long,
    ): CategoryBuilder = CategoryBuilder("longevity", "Longevity & Market Status", Weights.LONGEVITY, "Discontinued status, remaining support and age").apply {
        val now = calendar(nowMillis)
        val remainingYears = { dateStr: String? -> dateStr?.let { parseDate(it)?.let { d -> monthsUntil(now, d) / 12.0 } } }
        val osYears = remainingYears(support.osUpdatesUntil)
        val secYears = remainingYears(support.securityUpdatesUntil)

        val remainingScore = { years: Double? ->
            when {
                years == null -> 5.0
                years <= 0 -> 1.0
                years < 1 -> 3.0
                years < 2 -> 5.5
                years < 3 -> 7.5
                years < 4 -> 9.0
                else -> 10.0
            }
        }
        val release = spec?.releaseDate?.takeIf { it.isNotBlank() }
        val ageYears = release?.let { parseDate(it)?.let { d -> monthsBetween(d, now) / 12.0 } }
        val ageScore = when {
            ageYears == null -> 6.0
            ageYears <= 1 -> 10.0
            ageYears <= 2 -> 9.0
            ageYears <= 3 -> 7.5
            ageYears <= 5 -> 5.0
            ageYears <= 7 -> 3.0
            else -> 1.5
        }
        fun horizonText(years: Double?): String = when {
            years == null -> "Unknown"
            years <= 0 -> "Ended"
            else -> "${fmt(years)} years left"
        }
        add("securityHorizon", "Security Support Remaining",
            horizonText(secYears), remainingScore(secYears), 0.35,
            "Time left before security patches stop", OptionSource.POLICY)
        add("osHorizon", "OS Support Remaining",
            horizonText(osYears), remainingScore(osYears), 0.25,
            "Time left before Android upgrades stop", OptionSource.POLICY)
        add("discontinued", "Availability", if (support.discontinued) "Discontinued" else "Currently sold",
            if (support.discontinued) 5.0 else 10.0, 0.20,
            "Sales discontinuation affects replacement parts and resale value", OptionSource.POLICY)
        add("age", "Release Age", release ?: "Unknown",
            ageScore, 0.20, "Hardware aging and battery wear over time", OptionSource.CATALOG)
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun policyYears(policy: String): Int {
        val regex = Regex("(\\d+)\\s*years?", RegexOption.IGNORE_CASE)
        return regex.findAll(policy).map { it.groupValues[1].toIntOrNull() ?: 0 }.maxOrNull() ?: 0
    }

    private fun calendar(millis: Long): Calendar = Calendar.getInstance(Locale.US).apply { timeInMillis = millis }

    private fun parseDate(value: String?): Calendar? {
        if (value.isNullOrBlank()) return null
        val normalized = value.trim().take(10)
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.isLenient = false
            val date = sdf.parse(normalized) ?: return null
            calendar(date.time)
        } catch (_: Exception) {
            // Some devices report "2026-10" instead of "2026-10-01".
            try {
                val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
                sdf.isLenient = false
                val date = sdf.parse(normalized.take(7)) ?: return null
                calendar(date.time)
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun monthsBetween(start: Calendar, end: Calendar): Int {
        return abs(monthsUntil(start, end))
    }

    private fun monthsUntil(start: Calendar, end: Calendar): Int {
        return (end.get(Calendar.YEAR) - start.get(Calendar.YEAR)) * 12 +
            (end.get(Calendar.MONTH) - start.get(Calendar.MONTH))
    }

    fun round1(value: Double): Double = round(value * 10.0) / 10.0

    fun fmt(value: Double): String = if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(Locale.US, "%.1f", value)
}
