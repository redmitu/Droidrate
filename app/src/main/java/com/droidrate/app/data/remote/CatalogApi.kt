package com.droidrate.app.data.remote

import com.droidrate.app.data.local.SettingsStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Fetches the online device catalog, SoC tier table and Wikipedia context. */
class CatalogApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true },
) {

    data class WikiInfo(val summary: String, val url: String)

    fun fetchText(url: String): Result<String> = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Droidrate/1.0 (Android hardware rating app)")
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            response.body.string().takeIf { it.isNotBlank() } ?: error("Empty response")
        }
    }

    /** Returns a short, sourced Wikipedia extract for a device if one exists. */
    fun fetchWikipedia(deviceName: String): Result<WikiInfo> = runCatching {
        val query = deviceName.replace(Regex("[^A-Za-z0-9 ]"), " ").trim().replace(Regex("\\s+"), " ")
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        val url = "${SettingsStore.WIKIPEDIA_API}?action=query&format=json&prop=extracts" +
            "&exintro=1&explaintext=1&exsentences=2&redirects=1&generator=search" +
            "&gsrsearch=$encoded&gsrlimit=1&origin=*"
        val body = fetchText(url).getOrThrow()
        val root = json.parseToJsonElement(body).jsonObject
        val pages = root["query"]?.jsonObject?.get("pages")?.jsonObject ?: error("No Wikipedia result")
        val page = pages.values.firstOrNull()?.jsonObject ?: error("No Wikipedia page")
        val extract = page["extract"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: error("No extract")
        val title = page["title"]?.jsonPrimitive?.content ?: deviceName
        WikiInfo(
            summary = extract,
            url = "https://en.wikipedia.org/wiki/" + title.replace(" ", "_"),
        )
    }
}
