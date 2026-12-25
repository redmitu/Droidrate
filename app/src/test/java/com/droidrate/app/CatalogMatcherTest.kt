package com.droidrate.app

import com.droidrate.app.data.model.DetectedHardware
import com.droidrate.app.domain.CatalogMatcher
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CatalogMatcherTest {

    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
    private val catalog = json
        .decodeFromString<com.droidrate.app.data.model.DeviceCatalog>(File("../data/devices.json").readText())
        .devices

    @Test
    fun `matches exact build model strings`() {
        val detected = DetectedHardware(manufacturer = "Google", model = "Pixel 8 Pro", device = "husky")
        val match = CatalogMatcher.match(detected, catalog)
        assertNotNull(match)
        assertEquals("google-pixel-8-pro", match!!.spec.id)
        assertTrue(match.confidence >= 0.9)
    }

    @Test
    fun `matches samsung model codes via aliases`() {
        val detected = DetectedHardware(manufacturer = "samsung", model = "SM-S928B", device = "tama")
        val match = CatalogMatcher.match(detected, catalog)
        assertNotNull(match)
        assertEquals("samsung-galaxy-s24-ultra", match!!.spec.id)
    }

    @Test
    fun `matches via codename when model is opaque`() {
        val detected = DetectedHardware(manufacturer = "OnePlus", model = "CPH2655", hardware = "sunset")
        val match = CatalogMatcher.match(detected, catalog)
        assertNotNull(match)
        assertEquals("oneplus-13", match!!.spec.id)
    }

    @Test
    fun `does not force a match for unknown hardware`() {
        val detected = DetectedHardware(manufacturer = "ObscureBrand", model = "X9000 Ultra Proto")
        assertNull(CatalogMatcher.match(detected, catalog))
    }

    @Test
    fun `searches by brand model and soc`() {
        val results = CatalogMatcher.search("pixel 9", catalog)
        assertTrue(results.isNotEmpty())
        assertTrue(results.any { it.id == "google-pixel-9-pro" })
        assertTrue(CatalogMatcher.search("Dimensity 9400", catalog).isNotEmpty())
    }
}
