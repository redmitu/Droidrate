package com.droidrate.app

import com.droidrate.app.data.model.*
import com.droidrate.app.domain.RatingEngine
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class RatingEngineTest {

    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
    private val catalog: DeviceCatalog by lazy {
        json.decodeFromString<DeviceCatalog>(File("../data/devices.json").readText())
    }
    private val socs: SocTierCatalog by lazy {
        json.decodeFromString<SocTierCatalog>(File("../data/soc_tiers.json").readText())
    }

    private fun spec(id: String): DeviceSpec = catalog.devices.first { it.id == id }
    private val now = 1_796_000_000_000L // ~2026-11-30

    @Test
    fun `flagship with active security scores above legacy unsupported phone`() {
        val modern = RatingEngine.rate(spec("google-pixel-10-pro"), null, socs, now)
        val legacy = RatingEngine.rate(spec("google-pixel-3-xl"), null, socs, now)

        assertTrue("Modern flagship ${modern.overallScore} should exceed 8.0", modern.overallScore > 8.0)
        assertTrue("Legacy phone ${legacy.overallScore} should be below 5.0", legacy.overallScore < 5.0)
        assertTrue(modern.overallScore > legacy.overallScore + 3.0)
        assertEquals(RatingTier.ELITE, modern.tier)
        assertEquals(RatingTier.LEGACY, legacy.tier)
    }

    @Test
    fun `every score stays within 0 to 10 and weights sum to 100`() {
        catalog.devices.forEach { device ->
            val result = RatingEngine.rate(device, null, socs, now)
            assertTrue("${device.id} overall ${result.overallScore}", result.overallScore in 0.0..10.0)
            assertTrue("${device.id} hardware ${result.hardwareScore}", result.hardwareScore in 0.0..10.0)
            assertEquals(10, result.categories.size)
            assertTrue(result.options.size >= 30)
            assertEquals(100.0, result.categories.sumOf { it.weightPercent }, 0.01)
            result.options.forEach {
                assertTrue("${device.id} option ${it.label}", it.score in 0.0..10.0)
            }
        }
    }

    @Test
    fun `ended security updates produce a warning and lower score than supported sibling`() {
        val supported = RatingEngine.rate(spec("google-pixel-8"), null, socs, now)
        val ended = RatingEngine.rate(spec("google-pixel-5"), null, socs, now)

        assertEquals(SupportState.ACTIVE, supported.support.securityUpdates)
        assertEquals(SupportState.ENDED, ended.support.securityUpdates)
        assertTrue(ended.warnings.any { it.contains("Security updates have ended") })
        assertTrue(supported.overallScore > ended.overallScore)
    }

    @Test
    fun `category score equals weighted mean of its options`() {
        val result = RatingEngine.rate(spec("samsung-galaxy-s25-ultra"), null, socs, now)
        result.categories.forEach { category ->
            val opts = result.options.filter { it.id.startsWith("${category.id}.") }
            val totalWeight = opts.sumOf { it.weightInCategory }
            val expected = RatingEngine.round1(opts.sumOf { it.score * it.weightInCategory } / totalWeight)
            assertEquals("Category ${category.id}", expected, category.score, 0.11)
        }
    }

    @Test
    fun `discontinued status is reflected separately from security status`() {
        val s24 = spec("samsung-galaxy-s24")
        val result = RatingEngine.rate(s24, null, socs, now)
        val stillSold = RatingEngine.rate(s24.copy(discontinued = false), null, socs, now)

        assertTrue(result.support.discontinued)
        assertEquals(SupportState.ACTIVE, result.support.securityUpdates)
        assertTrue(result.warnings.any { it.contains("Discontinued") })
        assertTrue("Discontinued version ${result.overallScore} should score below in-production ${stillSold.overallScore}",
            result.overallScore < stillSold.overallScore)
        assertEquals(
            5.0,
            result.options.first { it.id == "longevity.discontinued" }.score,
            0.01,
        )
    }

    @Test
    fun `print README example scores`() {
        listOf(
            "google-pixel-10-pro", "samsung-galaxy-s25-ultra", "google-pixel-8",
            "google-pixel-5", "google-pixel-3-xl", "samsung-galaxy-s24",
        ).forEach { id ->
            val r = RatingEngine.rate(spec(id), null, socs, now)
            println(
                "README_SCORE $id overall=${RatingEngine.fmt(r.overallScore)} " +
                    "hardware=${RatingEngine.fmt(r.hardwareScore)} " +
                    "os=${r.support.osUpdates} security=${r.support.securityUpdates} " +
                    "discontinued=${r.support.discontinued} " +
                    "adjust=${r.supportAdjustment} " +
                    "categories=${r.categories.joinToString { "${it.id}:${it.score}" }}",
            )
        }
    }

    @Test
    fun `unknown device is still rated from detected hardware`() {
        val detected = DetectedHardware(
            manufacturer = "Acme", model = "UnknownPhone",
            androidVersion = "15", apiLevel = 35, securityPatchLevel = "2026-10-01",
            cpuCores = 8, cpuMaxFreqMhz = 3200, totalRamMb = 8192,
            internalStorageGb = 128, screenSizeInches = 6.5,
            wifiFeatures = listOf("Wi-Fi 6"), hasBluetooth = true, hasNfc = true,
            cameraCount = 3, sensors = listOf("accelerometer", "gyroscope", "fingerprint"),
        )
        val result = RatingEngine.rate(null, detected, socs, now)
        assertNull(result.device)
        assertTrue(result.confidence < 0.6)
        assertTrue(result.overallScore in 4.0..9.0)
        assertTrue(result.warnings.any { it.contains("not found in the online catalog") })
    }
}
