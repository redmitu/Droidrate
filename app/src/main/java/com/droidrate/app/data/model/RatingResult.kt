package com.droidrate.app.data.model

enum class SupportState { ACTIVE, ENDED, UNKNOWN }

data class SupportStatus(
    val discontinued: Boolean = false,
    val osUpdates: SupportState = SupportState.UNKNOWN,
    val osUpdatesUntil: String? = null,
    val securityUpdates: SupportState = SupportState.UNKNOWN,
    val securityUpdatesUntil: String? = null,
    val policy: String = "",
)

data class CategoryScore(
    val id: String,
    val title: String,
    val score: Double,
    val weightPercent: Double,
    val summary: String,
    val details: String,
)

/** One individual hardware / support option rated on a 0.0–10.0 scale. */
data class OptionScore(
    val id: String,
    val label: String,
    val value: String,
    val score: Double,
    val weightInCategory: Double,
    val explanation: String,
    val source: OptionSource,
)

enum class OptionSource { CATALOG, DEVICE, ESTIMATE, POLICY }

enum class RatingTier(val label: String, val description: String) {
    ELITE("Elite Flagship", "Top-tier hardware with strong longevity"),
    FLAGSHIP("Flagship", "Premium performance and features"),
    PREMIUM("Premium / Upper-Mid", "Great value with near-flagship traits"),
    MIDRANGE("Solid Midrange", "Capable everyday device"),
    BUDGET("Entry / Budget", "Essential features at a lower cost"),
    LEGACY("Legacy / Unsupported", "Outdated or no longer receiving updates");

    companion object {
        fun from(score: Double): RatingTier = when {
            score >= 9.0 -> ELITE
            score >= 8.0 -> FLAGSHIP
            score >= 7.0 -> PREMIUM
            score >= 5.5 -> MIDRANGE
            score >= 4.0 -> BUDGET
            else -> LEGACY
        }
    }
}

data class RatingResult(
    val device: DeviceSpec?,
    val detected: DetectedHardware?,
    val overallScore: Double,
    val hardwareScore: Double,
    val supportAdjustment: Double,
    val tier: RatingTier,
    val support: SupportStatus,
    val categories: List<CategoryScore>,
    val options: List<OptionScore>,
    val highlights: List<String>,
    val warnings: List<String>,
    val confidence: Double,
    val matchedBy: String,
    val wikipediaSummary: String? = null,
    val generatedAt: Long = System.currentTimeMillis(),
) {
    val displayName: String
        get() = device?.displayName
            ?: listOf(detected?.manufacturer, detected?.model).filterNotNull().joinToString(" ").trim()
                .ifBlank { "Unknown Android device" }
}
