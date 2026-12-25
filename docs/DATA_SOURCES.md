# Data sources & accuracy

Droidrate combines **on-device hardware detection** with **internet-sourced
specification data**.

## Online sources

1. **Droidrate device catalog** — `data/devices.json`, served over HTTPS from
   this repository's `main` branch and refreshed by the app on launch.
   Contains curated manufacturer specifications, release dates, discontinued
   flags and published OS/security update windows for 77+ Android devices.
   Can be overridden in Settings with any compatible HTTPS catalog URL.
2. **Droidrate SoC tier table** — `data/soc_tiers.json`, relative CPU/GPU/
   efficiency classes for 72+ mobile platforms. These are heuristic classes,
   not measured benchmark scores.
3. **Wikipedia API** — `en.wikipedia.org/w/api.php`, used for an optional short
   sourced summary attached to the matched device. Never used to compute scores.
4. **Bundled offline copy** — the same two JSON files ship inside the APK as
   assets, so the app still works without a connection. Successful online
   refreshes are cached locally.

## On-device readings

Read directly through public Android APIs with **no dangerous permissions**:
`Build.*` (model, brand, codename, Android version, security patch),
`ActivityManager.MemoryInfo` (RAM), `StatFs` (storage), `WindowManager`
(display size/refresh), `CameraManager`, `SensorManager`, `WifiManager`,
`PackageManager` feature flags and `/sys` / `/proc/cpuinfo` for CPU details.

The manifest declares only `INTERNET` and `ACCESS_NETWORK_STATE`. No analytics,
advertising IDs, location, contacts, or accounts.

## Matching devices

OEM model strings are messy (`Pixel 8 Pro`, `SM-S928B`, `CPH2655`, `24129PN74G`).
`CatalogMatcher` normalizes `Build.MANUFACTURER`, `MODEL`, `DEVICE`, `PRODUCT`,
`HARDWARE` and `BOARD`, compares them against catalog models, aliases and
codenames, and only accepts a match above 55% confidence. When no match is
found, the app still rates the phone using live hardware readings and clearly
labels the lower confidence.

## Known limitations

- Exact cellular generation (5G vs 4G), battery capacity in mAh, and camera
  sensor sizes are not reliably exposed to apps without permissions; those
  values come from the catalog where available.
- Update windows reflect published manufacturer policies at the catalog's
  `updated` date. Regional SKUs and carrier variants can differ.
- A curated catalog cannot cover every phone on Earth. You can contribute new
  entries, fix specs, or host your own catalog URL (see `CONTRIBUTING.md`).
- Security status for obscure or unlisted devices is conservative ("Unknown")
  and never silently assumed to be active.

## Contributing data

Add or correct entries in `data/devices.json` (schema in `data/schema.json`) and
run `python3 tools/validate_catalog.py` before opening a pull request.
