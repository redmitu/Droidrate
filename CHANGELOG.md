# Changelog

All notable changes to Droidrate are documented here. Format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.0.0] - 2026-12-25

### Added
- Initial release of Droidrate for Android 6.0 (API 23) through latest Android.
- Live hardware detection without dangerous permissions.
- Online device catalog (77 devices) and SoC tier table (72 SoCs) with bundled
  offline fallback, local cache, and custom catalog URL support.
- Deterministic 0.0–10.0 rating across 10 weighted categories and 35–42
  individually scored hardware and support options.
- Explicit discontinued, OS-update and security-update status with visible
  score impact and warnings.
- Dashboard with animated score ring, category bars, support chips and highlights.
- Full per-option breakdown, spec sheet, catalog search, device comparison,
  and settings (theme, online lookup, Wikipedia context, cache).
- Unit tests, catalog validator, CI workflow and documentation.
