package com.droidrate.app.domain

import com.droidrate.app.data.model.DetectedHardware
import com.droidrate.app.data.model.DeviceSpec

/**
 * Resolves Android [Build] fields to a curated catalog entry.
 * OEM model strings are inconsistent ("Pixel 8 Pro", "SM-S928B", "24129PN74G"),
 * so we score several signals and only accept a match above [MIN_CONFIDENCE].
 */
object CatalogMatcher {

    const val MIN_CONFIDENCE = 0.55

    data class Match(val spec: DeviceSpec, val confidence: Double, val reason: String)

    fun match(detected: DetectedHardware, catalog: List<DeviceSpec>): Match? {
        val brand = normalize(detected.manufacturer) ?: ""
        val model = normalize(detected.model)
        val device = normalize(detected.device)
        val product = normalize(detected.product)
        val hardware = normalize(detected.hardware)
        val board = normalize(detected.board)
        val signals = listOfNotNull(model, device, product, hardware, board).distinct()

        if (signals.isEmpty()) return null

        var best: Match? = null
        for (spec in catalog) {
            val specBrand = normalize(spec.brand) ?: ""
            val brandBonus = when {
                specBrand.isEmpty() || brand.isEmpty() -> 0.0
                specBrand == brand || brand.contains(specBrand) || specBrand.contains(brand) -> 0.10
                brandAliasesMatch(specBrand, brand) -> 0.10
                else -> -0.25
            }

            val candidates = buildList {
                add(spec.model)
                addAll(spec.aliases)
                if (spec.codename.isNotBlank()) add(spec.codename)
            }.mapNotNull { normalize(it) }.distinct()

            for (candidate in candidates) {
                val score = compare(candidate, brand, signals, spec.codename) + brandBonus
                val clamped = score.coerceIn(0.0, 1.0)
                if (clamped >= MIN_CONFIDENCE && (best == null || clamped > best.confidence)) {
                    best = Match(spec, clamped, describeMatch(candidate, signals))
                }
            }
        }
        return best
    }

    fun search(query: String, catalog: List<DeviceSpec>, limit: Int = 40): List<DeviceSpec> {
        val q = normalize(query) ?: return catalog.take(limit)
        if (q.isBlank()) return catalog.take(limit)
        val tokens = q.split(" ").filter { it.length > 1 }
        return catalog.map { spec ->
            val haystack = normalize(
                (listOf(spec.brand, spec.model, spec.codename, spec.soc) + spec.aliases).joinToString(" ")
            ) ?: ""
            val score = when {
                haystack == q -> 100
                haystack.startsWith(q) -> 85
                haystack.contains(q) -> 70
                tokens.isNotEmpty() && tokens.all { haystack.contains(it) } -> 60
                else -> tokens.count { haystack.contains(it) } * 12
            }
            score to spec
        }.filter { it.first > 0 }
            .sortedWith(compareByDescending<Pair<Int, DeviceSpec>> { it.first }.thenBy { it.second.displayName })
            .take(limit)
            .map { it.second }
    }

    private fun compare(
        candidate: String,
        brand: String,
        signals: List<String>,
        codename: String,
    ): Double {
        for (signal in signals) {
            if (signal == candidate) return 0.95
            val stripped = candidate.removePrefix(brand)
            if (stripped.isNotEmpty() && signal == stripped) return 0.93
            if (signal.length >= 5 && candidate.length >= 5 &&
                (signal.startsWith(candidate) || candidate.startsWith(signal))
            ) {
                return 0.82
            }
        }
        if (codename.isNotBlank()) {
            val code = normalize(codename)
            if (code != null && signals.any { it == code }) return 0.88
        }
        // Token overlap catches e.g. "SM-S928B" vs "Galaxy S24 Ultra" only via aliases,
        // and "Pixel 8 Pro" vs "Pixel8Pro".
        val candTokens = candidate.split(" ").filter { it.length > 1 }.toSet()
        var bestOverlap = 0.0
        for (signal in signals) {
            val sigTokens = signal.split(" ").filter { it.length > 1 }.toSet()
            if (candTokens.isEmpty() || sigTokens.isEmpty()) continue
            val intersection = candTokens.intersect(sigTokens).size
            val union = candTokens.union(sigTokens).size
            val jaccard = intersection.toDouble() / union
            val containment = intersection.toDouble() / minOf(candTokens.size, sigTokens.size)
            bestOverlap = maxOf(bestOverlap, jaccard * 0.7 + containment * 0.3)
        }
        return bestOverlap * 0.85
    }

    private fun brandAliasesMatch(specBrand: String, brand: String): Boolean {
        val groups = listOf(
            setOf("samsung", "samsungelectronics"),
            setOf("google", "googleinc"),
            setOf("oneplus"),
            setOf("xiaomi", "redmi", "poco", "xiaominc"),
            setOf("motorola", "moto", "motorolamobility"),
            setOf("nothing", "nothingtechnology"),
            setOf("asus", "asustekcomputeronc"),
            setOf("realme", "realmeglobal"),
            setOf("oppo", "oppoandroid"),
            setOf("honor", "honordevice"),
            setOf("sony", "sonymobile", "sonyericsson"),
            setOf("vivo", "vivoinc"),
        )
        return groups.any { group -> group.contains(specBrand) && group.contains(brand) }
    }

    private fun describeMatch(candidate: String, signals: List<String>): String {
        val exact = signals.any { it == candidate }
        return if (exact) "Exact model / alias match ($candidate)" else "Fuzzy model match ($candidate)"
    }

    fun normalize(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val out = value.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .replace(Regex("\\b(5g|4g|lte|dual|sim|global|international|europe|us|unlocked|td|ra|pn|sm)\\b"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
        return out.ifBlank { null }
    }
}
