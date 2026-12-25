# Architecture

Droidrate is a single-module Kotlin + Jetpack Compose app using a lightweight
MVVM / repository split with no heavy DI framework.

```
ui/                Compose screens, Material 3 theme, navigation, visuals
viewmodel/         DroidrateViewModel (AndroidViewModel, StateFlow)
data/
  local/           DeviceHardwareProbe, CatalogCache, SettingsStore (DataStore)
  remote/          CatalogApi (OkHttp + Wikipedia API)
  model/           @Serializable catalog DTOs and domain models
  repository/      DeviceRepository — orchestrates detection, online lookup, matching
domain/
  CatalogMatcher   Build.* → catalog entry resolution
  RatingEngine     Pure, deterministic 0.0–10.0 scoring engine (unit tested)
```

## Data flow

1. `DeviceRepository.initialize()` reads settings and calls `refresh()`.
2. `DeviceHardwareProbe` reads public Android APIs (no dangerous permissions).
3. Bundled `devices.json` / `soc_tiers.json` are loaded from assets; if online
   lookup is enabled, the remote copies are fetched in parallel with OkHttp,
   validated, cached to `filesDir`, and preferred over the bundle.
4. `CatalogMatcher.match()` resolves the running phone to a catalog entry using
   brand, model, aliases and codename signals.
5. `RatingEngine.rate()` produces 10 weighted category scores and 35–42
   individual option scores, support status, warnings, highlights and confidence.
6. `AppState` (StateFlow) drives the Compose UI. An optional Wikipedia extract
   is attached asynchronously when enabled.

## Offline & failure handling

- Network failure → cached catalog → bundled catalog, with a clear status label.
- Unmatched device → rated from live on-device readings with lower confidence.
- Custom catalog URL can be set in Settings; HTTPS-only and cleartext blocked.

## Build & test

Requires a full JDK 21+ (`javac` and `jlink`), Android SDK platform `37.2` and build-tools `37.0.0`.
Gradle wrapper manages Gradle itself.

```
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
python3 tools/validate_catalog.py
```

`minSdk = 23` (Android 6.0) · `targetSdk / compileSdk = 36` (latest Android).
