# Open-source battery monitors: what they read and what VOLTAGE can reuse

Reader: VOLTAGE developers choosing data sources, normalisation and reusable components.
Researched 2026-12-18 from each repository's default branch (metadata via GitHub API, code read locally, nothing copied). Platform facts are in [android-battery-apis.md](android-battery-apis.md), OEM quirks in [oem-notes.md](oem-notes.md).

VOLTAGE is Apache-2.0. GPL code cannot be included. MIT code can be included with its copyright and licence notice kept. Code without a licence cannot be used at all.

## Summary table

Stars and "last push" from the GitHub API on 2026-12-18.

| Project | Licence | Last push | ★ | Stack | Data sources | Current normalisation | UI | Reuse in Apache-2.0 |
|---|---|---|---|---|---|---|---|---|
| [montafra/beam](https://github.com/montafra/beam) (F-Droid `montafra.beam`) | MIT | 2026-12-11 | 192 | Kotlin, Compose M3, minSdk 28, target 36 | `BatteryManager` CURRENT_NOW, CHARGE_COUNTER, `computeChargeTimeRemaining`; `ACTION_BATTERY_CHANGED` | `getLongProperty`, `Long.MIN_VALUE` → null; user `currentScalar` + `invertCurrent`; default multiplies by −1 (shows discharge as positive) | Persistent notification, QS tile, 2 home widgets, custom Compose history chart | Yes (MIT) |
| [dijia1124/PlusPlusBattery](https://github.com/dijia1124/PlusPlusBattery) (F-Droid) | MIT | 2026-12-09 | 531 | Kotlin, Compose, Hilt, Room, WorkManager, libsu; minSdk 31 | `BatteryManager`, `EXTRA_VOLTAGE`; root: `/sys/class/oplus_chg/battery/*`, generic power_supply, logcat | User calibration multiplier (mA/µA), "dual battery" ×2 on power | Dashboard, custom Compose power chart, cycle history (Room), CSV export | Yes (MIT); OPlus-specific |
| [xiaoeyv/Charge-X](https://github.com/xiaoeyv/Charge-X) | MIT | 2026-12-15 | 19 | Java, Views, minSdk 24, target 34; FGS `dataSync` | sysfs `/sys/class/power_supply` first (uevent parsing), fallback `BatteryManager`; charge-counter calibration | Calibrates unit (µA vs mA) against charge-counter delta over ~20 samples; refuses to guess if uncalibrated; forces discharge sign when unplugged | Custom gauge views, home widget, CSV | Yes (MIT); young project, few users |
| [pgaskin/batterytile](https://github.com/pgaskin/batterytile) (F-Droid) | MIT | 2026-09-22 | 15 | Java, minSdk 31 | CURRENT_NOW, temperature, time | Assumes µA (/1000), no quirk handling | QS tile only | Yes, but trivial |
| [tswistak/Battery-Monitor](https://github.com/tswistak/Battery-Monitor) (F-Droid `codes.swistak.batterymonitor`) | GPL-3.0-or-later (fork of BatteryBot Pro) | 2026-12-18 | 147 | Kotlin, Compose M3, MPAndroidChart Compose, Shizuku 13.1.5, libsu; minSdk 26, target 37; FGS `specialUse` | `BatteryManager`, readable sysfs, Shizuku/root `dumpsys battery`, OEM providers (Huawei, others), PowerMonitor (API 35) | Auto multiplier detector (×1…×1000, sign from status), Huawei Kirin mA path, user multiplier | Live screen, history charts, alarms, 2 widgets, diagnostics | No (GPL). Ideas only |
| [Solarphlare/BatteryTile](https://github.com/Solarphlare/BatteryTile) | GPL-3.0 | 2026-04-01 | 92 | Java, minSdk 29 | CURRENT_NOW/AVERAGE, `EXTRA_VOLTAGE` | Samsung → treated as mA, others /1000 | QS tile, formatter | No (GPL) |
| [VR-25/acc](https://github.com/VR-25/acc) | GPL-3.0 | 2025-06-06 | 2 504 | Shell daemon (Magisk/KernelSU module), root | sysfs `battery/`, `bms/`, `rt*-charger/` `current_now`, `voltage_now`; `dumpsys battery`; writes charge-control nodes | `ampFactor` config; value ≥ 16 000 → µA | CLI; front-ends (AccA) | No (GPL). Path lists useful as reference |
| [MatteCarra/AccA](https://github.com/MatteCarra/AccA) | GPL-3.0 | 2024-06-17 | 1 407 | Kotlin, minSdk 16, target 31 | Parses `acc` output (`CURRENT_NOW=`, `CHARGE_COUNTER=`) | Calibration: 11 samples, \|I\| > 10 000 → µA, V > 1 000 000 → µV; "inverted, friendly" current | Dashboard, QS tile | No (GPL); stale |
| [sriharshaarangi/BatteryChargeLimit](https://github.com/sriharshaarangi/BatteryChargeLimit) (F-Droid) | GPL-3.0 | 2023-03-11 | 425 | Kotlin, target 28 | Root, writes `/sys/class/power_supply/battery/charging_enabled` | — | Widget, FGS | No (GPL); inactive |
| [rmanor/currentwidget](https://github.com/rmanor/currentwidget) | none | 2016-01-29 | 28 | Java | sysfs current files | — | Widget | No (no licence); dead |

Sources for licences: repository `LICENSE` files and [F-Droid metadata](https://gitlab.com/fdroid/fdroiddata/-/tree/master/metadata) (`codes.swistak.batterymonitor`, `com.dijia1124.plusplusbattery`, `montafra.beam`, `net.pgaskin.batterytile`, `com.slash.batterychargelimit`).

## Findings that matter for VOLTAGE

1. **Nobody trusts the documented unit.** Every app with real users has a unit fix: threshold (AccA, acc), status-based detector (Battery-Monitor), charge-counter calibration (Charge-X), vendor rule (BatteryTile: Samsung), or a manual multiplier (Beam, PlusPlusBattery). Combining auto-detection with a manual override is common.
2. **Sign is user-configurable in most apps** (Beam invert switch, Battery-Monitor detector). Display conventions differ: Beam shows discharge as positive by default.
3. **Dual-cell** is handled only by PlusPlusBattery (manual ×2). See [oem-notes.md, dual-cell section](oem-notes.md#5-dual-cell-phones).
4. **FGS type:** the two Compose apps with continuous monitoring (Beam, Battery-Monitor) use `specialUse`; Battery-Monitor's subtype text is "Continuous battery monitoring and user-visible battery status information." PlusPlusBattery and Charge-X use `dataSync`, which on Android 15+ is limited to 6 h/24 h.
5. **Privileged access is optional everywhere.** Battery-Monitor layers BatteryManager → readable sysfs → Shizuku/root `dumpsys battery`; PlusPlusBattery shows root-only fields separately. No app requires Shizuku.
6. **Vendor background-settings deep links** (Huawei/Honor/Xiaomi …) are implemented in Beam (MIT) and Battery-Monitor (GPL). Component names are facts, not code, but the MIT implementation is the one that can be adapted with attribution.
7. **Charts:** Beam and PlusPlusBattery draw custom Compose charts; Battery-Monitor uses MPAndroidChart's Compose wrapper (Apache-2.0 library).

## Reusable components (licence-compatible)

| Component | From | Licence | Value |
|---|---|---|---|
| `BatterySnapshot` / `Battery` data model with scalar + invert | Beam | MIT | Small; mostly a pattern, rewrite is cheap |
| Vendor battery-settings intent list | Beam `VendorBatterySettings.kt` | MIT | Saves research on OEM screens |
| Charge-counter based unit calibration | Charge-X `Sampler.java` | MIT | Good algorithm; Java and Chinese comments, reimplement in Kotlin |
| OPlus root sysfs reading | PlusPlusBattery | MIT | Only if VOLTAGE adds a root/Shizuku "advanced" mode |

Recommendation: reimplement rather than copy; keep MIT notices if any file is adapted. Use GPL projects only as behavioural reference.
