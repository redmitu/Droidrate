package com.droidrate.app.data.local

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Reads the bundled offline catalog and caches the latest online refresh. */
class CatalogCache(private val context: Context) {

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun readBundled(name: String): String? = runCatching {
        context.assets.open(name).bufferedReader().use { it.readText() }
    }.getOrNull()

    fun readCached(name: String): CachedEntry? {
        val file = File(context.filesDir, "catalog_$name")
        if (!file.exists()) return null
        return runCatching {
            CachedEntry(file.readText(), file.lastModified())
        }.getOrNull()
    }

    fun writeCached(name: String, content: String) {
        try {
            val file = File(context.filesDir, "catalog_$name")
            file.writeText(content)
        } catch (_: Exception) {
            // Storage full or unavailable; keep previous cache.
        }
    }

    fun clear() {
        context.filesDir.listFiles { file -> file.name.startsWith("catalog_") }?.forEach { file ->
            try {
                file.delete()
            } catch (_: Exception) {
                // Ignore files that cannot be removed.
            }
        }
    }

    data class CachedEntry(val content: String, val timestampMillis: Long) {
        val ageHours: Int
            get() = ((System.currentTimeMillis() - timestampMillis) / (1000L * 60 * 60)).toInt()

        val formattedDate: String
            get() = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestampMillis))
    }
}
