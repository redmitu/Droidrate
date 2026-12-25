# Droidrate scoring methodology

Every rating is a number from **0.0 to 10.0**, produced by a deterministic,
open-source scoring engine (`app/src/main/java/com/droidrate/app/domain/RatingEngine.kt`).

No secret weights, no pay-to-win, no synthetic benchmark claims. Every category
score is the weighted mean of the individual option scores shown in the app, so
you can see exactly why a phone got its score.

## 1. Category weights

| # | Category | Weight | What it measures |
|---|----------|-------:|------------------|
| 1 | Performance | 18% | CPU class, GPU class, power efficiency |
| 2 | Memory (RAM) | 8% | Capacity and RAM generation |
| 3 | Storage | 6% | Capacity, UFS/eMMC speed, microSD |
| 4 | Display | 12% | Panel, refresh rate, brightness, HDR, size, glass |
| 5 | Camera System | 12% | Main, ultra-wide, telephoto/zoom, selfie, video, OIS |
| 6 | Battery & Charging | 10% | Capacity, wired, wireless and reverse charging |
| 7 | Connectivity | 8% | Cellular, Wi-Fi, Bluetooth, NFC, USB, satellite |
| 8 | Build & Sensors | 6% | IP rating, biometrics, sensor suite, materials, weight |
| 9 | Software & Security | 12% | OS upgrade status, security status, installed patch, policy |
| 10 | Longevity & Market Status | 8% | Remaining security/OS support, discontinued status, age |

**Hardware score** = categories 1–8 renormalized to 100%.
**Final score** = all 10 categories (weights sum to 100%).
**Support adjustment** = `final − hardware`; negative values show the direct cost
of ended updates and discontinuation.

## 2. Every option is scored

The app rates each individual specification (typically 35–42 options per phone)
on a 0.0–10.0 scale. For example, the **Display** category contains:

| Option | Weight within category | Typical scale |
|--------|-----------------------:|---------------|
| Panel technology | 25% | LTPO AMOLED 10 → AMOLED 9 → OLED 8.8 → LCD 5.6 |
| Refresh rate | 22% | 185 Hz 10 → 120 Hz 9.2 → 90 Hz 6.8 → 60 Hz 4.2 |
| Peak brightness | 20% | 4000+ nits 10 → 2000 nits 8.6 → 1000 nits 6 → 700 nits 4.6 |
| HDR support | 10% | Yes 10 / No 4 |
| Screen size | 11% | 6.2–6.9 in 10, large/foldable 8.4 |
| Glass protection | 12% | Victus 2/3 10 → GG5 7 → GG3 5 → unrated 4 |

Each option is tagged with its source: **Catalog** (online spec database),
**Device** (read live from Android), **Policy** (official support window), or
**Estimate** (heuristic when data is missing).

Megapixels and clock speeds are used as transparent class heuristics, not as
claims of real-world camera or benchmark performance; sensor size, tuning and
thermal design also matter. See `data/soc_tiers.json` for the SoC tables.

## 3. Discontinued, OS updates and security updates

These are first-class inputs, not hidden penalties:

- **Discontinued** means the manufacturer no longer sells the device new. It
  affects availability, parts and resale value (Longevity option: 5.0/10) and
  adds a visible warning. It does *not* automatically mean the phone is insecure.
- **OS updates ended** sets the "OS Updates" option to 1.5/10 and "OS Support
  Remaining" to 1.0/10, and adds a warning.
- **Security updates ended** sets the "Security Updates" option to 1.5/10 and
  "Security Support Remaining" to 1.0/10, and adds a prominent warning. Security
  support is weighted more heavily than OS upgrades because unpatched
  vulnerabilities are an ongoing risk.
- **Active support** through a published future date scores 10/10 on status and
  scales remaining years up to 10/10 on longevity.
- **Unknown** status scores conservatively at 5/10 and is surfaced as a warning
  rather than assumed to be active. Installed security patch freshness is read
  from `Build.VERSION.SECURITY_PATCH` as an additional signal.
- **Support ceilings** prevent strong hardware from masking an unsupported
  device: ended security updates cap the final score at **3.9/10** (Legacy /
  Unsupported); active security with ended OS upgrades caps it at **6.9/10**
  (no Flagship tier); unknown security with ended OS caps at **5.4/10**. The
  cap is shown as a warning in the app. Discontinued status alone never caps the
  score — many discontinued phones still receive security patches.

## 4. Tiers

| Score | Tier |
|-------|------|
| 9.0–10.0 | Elite Flagship |
| 8.0–8.9 | Flagship |
| 7.0–7.9 | Premium / Upper-Mid |
| 5.5–6.9 | Solid Midrange |
| 4.0–5.4 | Entry / Budget |
| 0.0–3.9 | Legacy / Unsupported |

## 5. Confidence

| Situation | Confidence |
|-----------|-----------:|
| Exact model/alias match in online catalog | 97% |
| Fuzzy catalog match | 78% |
| On-device readings only (unknown device) | 48% |
| Minimal hardware data | 25% |

## 6. Reproducing a score

All inputs are public: `data/devices.json`, `data/soc_tiers.json`, the Android
`Build` / `ActivityManager` / `DisplayManager` readings, and the current date.
Run `./gradlew :app:testDebugUnitTest` to verify the engine against every device
in the catalog.
