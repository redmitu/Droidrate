package com.droidrate.app.data.repository

import android.content.Context
import com.droidrate.app.BuildConfig
import com.droidrate.app.data.local.CatalogCache
import com.droidrate.app.data.local.DarkTheme
import com.droidrate.app.data.local.DeviceHardwareProbe
import com.droidrate.app.data.local.AppSettings
import com.droidrate.app.data.local.SettingsStore
import com.droidrate.app.data.model.DeviceCatalog
import com.droidrate.app.data.model.DetectedHardware
import com.droidrate.app.data.model.RatingResult
import com.droidrate.app.data.model.SocTierCatalog
import com.droidrate.app.data.remote.CatalogApi
import com.droidrate.app.domain.CatalogMatcher
import com.droidrate.app.domain.RatingEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class OnlineStatus { LOADING, ONLINE, CACHED, OFFLINE }

data class AppState(
    val detected: DetectedHardware? = null,
    val catalog: DeviceCatalog = DeviceCatalog(),
    val socCatalog: SocTierCatalog = SocTierCatalog(),
    val rating: RatingResult? = null,
    val selectedDeviceId: String? = null,
    val settings: AppSettings? = null,
    val onlineStatus: OnlineStatus = OnlineStatus.LOADING,
    val sourceLabel: String = "Loading catalog…",
    val catalogUpdated: String = "",
    val cacheAgeHours: Int? = null,
    val wikipediaSummary: String? = null,
    val wikipediaUrl: String? = null,
    val message: String? = null,
    val isRefreshing: Boolean = false,
)

class DeviceRepository(private val context: Context) {

    private val cache = CatalogCache(context)
    private val settingsStore = SettingsStore(context)
    private val api = CatalogApi(json = cache.json)
    private val scope = CoroutineScope(Dispatchers.IO)

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    init {
        scope.launch {
            settingsStore.settings.collect { settings ->
                _state.update { it.copy(settings = settings) }
            }
        }
    }

    fun initialize() {
        scope.launch { refresh(forceOnline = false) }
    }

    fun refresh(forceOnline: Boolean = true) {
        scope.launch {
            _state.update { it.copy(isRefreshing = true, onlineStatus = OnlineStatus.LOADING) }
            val settings = settingsStore.settings.first()
            val detected = withContext(Dispatchers.Default) {
                runCatching { DeviceHardwareProbe.probe(context) }.getOrNull()
            }

            val bundledDevices = cache.json.decodeFromString<DeviceCatalog>(
                cache.readBundled("devices.json") ?: "{\"devices\":[]}"
            )
            val bundledSocs = cache.json.decodeFromString<SocTierCatalog>(
                cache.readBundled("soc_tiers.json") ?: "{\"tiers\":{}}"
            )

            var catalog = bundledDevices
            var socCatalog = bundledSocs
            var status = OnlineStatus.OFFLINE
            var sourceLabel = "Bundled catalog (offline)"
            var cacheAge: Int? = null
            var error: String? = null

            val cached = cache.readCached("devices.json")

            if (settings.onlineLookupEnabled) {
                val devicesUrl = settings.catalogUrl.takeIf { it.startsWith("https://") }
                    ?: SettingsStore.DEFAULT_CATALOG_URL
                val socUrl = if (devicesUrl == SettingsStore.DEFAULT_CATALOG_URL) {
                    SettingsStore.SOC_TIERS_URL
                } else {
                    devicesUrl.substringBeforeLast('/') + "/soc_tiers.json"
                }

                val devicesDeferred = async { api.fetchText(devicesUrl) }
                val socsDeferred = async { api.fetchText(socUrl) }

                val devicesResult = devicesDeferred.await()
                val socsResult = socsDeferred.await()
                if (devicesResult.isSuccess) {
                    runCatching {
                        val parsed = cache.json.decodeFromString<DeviceCatalog>(devicesResult.getOrThrow())
                        require(parsed.devices.isNotEmpty()) { "Catalog is empty" }
                        require(parsed.schemaVersion <= BuildConfig.CATALOG_SCHEMA_VERSION) { "Unsupported catalog schema" }
                        catalog = parsed
                        socsResult.onSuccess { cache.writeCached("soc_tiers.json", it) }
                        socsResult.onFailure { socCatalog = bundledSocs }
                        cache.writeCached("devices.json", devicesResult.getOrThrow())
                        status = OnlineStatus.ONLINE
                        sourceLabel = "Online catalog"
                    }.onFailure { error = "Online catalog invalid: ${it.message}" }
                } else {
                    error = "Could not reach online catalog: ${devicesResult.exceptionOrNull()?.message}"
                }
            }

            if (status == OnlineStatus.OFFLINE && cached != null) {
                runCatching {
                    catalog = cache.json.decodeFromString<DeviceCatalog>(cached.content)
                    cache.readCached("soc_tiers.json")?.let {
                        socCatalog = cache.json.decodeFromString(it.content)
                    }
                    status = OnlineStatus.CACHED
                    sourceLabel = "Cached online catalog"
                    cacheAge = cached.ageHours
                }.onFailure { error = "Cached catalog could not be read" }
            }

            val selectedId = _state.value.selectedDeviceId
            val selectedSpec = selectedId?.let { id -> catalog.devices.firstOrNull { it.id == id } }
            val match = if (detected != null && selectedSpec == null) {
                CatalogMatcher.match(detected, catalog.devices)
            } else null

            val targetSpec = selectedSpec ?: match?.spec
            val matchReason = when {
                selectedSpec != null -> "Selected from catalog"
                match != null -> match.reason
                else -> "On-device hardware probe"
            }

            val rating = RatingEngine.rate(
                spec = targetSpec,
                detected = detected,
                socCatalog = socCatalog,
                matchedBy = matchReason,
            )

            _state.update {
                it.copy(
                    detected = detected,
                    catalog = catalog,
                    socCatalog = socCatalog,
                    rating = rating,
                    onlineStatus = status,
                    sourceLabel = sourceLabel,
                    catalogUpdated = catalog.updated,
                    cacheAgeHours = cacheAge,
                    message = if (forceOnline) error else null,
                    isRefreshing = false,
                )
            }

            if (settings.useWikipedia && targetSpec != null && status != OnlineStatus.LOADING) {
                api.fetchWikipedia(targetSpec.displayName).onSuccess { info ->
                    _state.update {
                        it.copy(
                            wikipediaSummary = info.summary,
                            wikipediaUrl = info.url,
                            rating = it.rating?.copy(wikipediaSummary = info.summary),
                        )
                    }
                }
            }
        }
    }

    fun selectDevice(deviceId: String?) {
        _state.update { it.copy(selectedDeviceId = deviceId, wikipediaSummary = null, wikipediaUrl = null) }
        refresh(forceOnline = false)
    }

    fun clearCache() {
        cache.clear()
        _state.update { it.copy(message = "Cached catalog cleared") }
        refresh(forceOnline = true)
    }

    suspend fun setCatalogUrl(url: String) {
        settingsStore.update { it.copy(catalogUrl = url.trim()) }
        refresh(forceOnline = true)
    }

    suspend fun setOnlineEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(onlineLookupEnabled = enabled) }
        refresh(forceOnline = enabled)
    }

    suspend fun setWikipediaEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(useWikipedia = enabled) }
    }

    suspend fun setTheme(theme: DarkTheme) {
        settingsStore.update { it.copy(darkTheme = theme) }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }
}
