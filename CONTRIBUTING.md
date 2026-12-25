# Contributing to Droidrate

Thanks for helping make Droidrate better! Contributions to code, device data,
documentation and translations are all welcome.

## Quick checklist

1. Open an issue first for larger changes.
2. Fork the repo and create a branch from `main`.
3. Make your change (keep code style consistent with Kotlin conventions).
4. Run all checks before opening a PR:

```bash
python3 tools/validate_catalog.py
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

5. Open a pull request describing what changed and why.

## Adding or correcting a device

Edit `data/devices.json` following `data/schema.json`:

- Use a unique lowercase slug for `id`.
- Include as many real `aliases` (`Build.MODEL` / regional model numbers) and the
  `codename` as you can — these power automatic detection.
- `soc` **must** match a key in `data/soc_tiers.json`. If it is missing, add a
  tier entry with `cpu`, `gpu`, `efficiency` (0–10) and `year`.
- `discontinued` means no longer sold new; `osUpdatesUntil` and
  `securityUpdatesUntil` are official published end dates (or `null` if unknown).
- Keep `updated` at the top of the file current.

See `docs/DATA_SOURCES.md` for the source policy.

## Reporting inaccurate ratings

Use the **Incorrect device data** issue template and include:
- Device brand/model, `Build.MODEL` / `Build.PRODUCT` (if available)
- The incorrect spec or update status, with a source link
- The score Droidrate showed

## Code of conduct

Please follow our [Code of Conduct](.github/CODE_OF_CONDUCT.md).
