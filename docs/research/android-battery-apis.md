# Android battery data sources: platform facts

Reader: VOLTAGE developers implementing the data layer, the monitoring service and widgets.
Researched 2026-12-18. OEM-specific behaviour is in [oem-notes.md](oem-notes.md); other open-source apps are in [open-source-analysis.md](open-source-analysis.md).

Source snapshots:

- Public API: [developer.android.com BatteryManager reference](https://developer.android.com/reference/android/os/BatteryManager).
- Framework code: `frameworks/base` from [github.com/aosp-mirror/platform_frameworks_base](https://github.com/aosp-mirror/platform_frameworks_base) (mirror archived 2025-11-12, so code reflects AOSP as of that date).
- HAL, healthd, SELinux: `android.googlesource.com` `refs/heads/main`, fetched 2026-12-18.

Labels: **Fact** = read in the cited source. **Hypothesis** = inference, needs on-device check.

## 1. Data path

`/sys/class/power_supply/*` (kernel driver) → health HAL (`healthd` `BatteryMonitor` or a vendor HAL) → `BatteryService` (system_server) → `ACTION_BATTERY_CHANGED` broadcast and `BatteryManager.getIntProperty/getLongProperty`.

- **Fact:** the default healthd implementation copies `current_now`, `current_avg`, `charge_counter`, `charge_full`, `cycle_count` from sysfs **without unit conversion**; only `voltage_now` is divided by 1000 (µV → mV). Source: [healthd/BatteryMonitor.cpp `updateValues()`](https://android.googlesource.com/platform/system/core/+/refs/heads/main/healthd/BatteryMonitor.cpp). Consequence: if a kernel driver reports mA, apps receive mA.
- **Fact:** Linux defines `current_now` in µA, "Negative values are used for discharging batteries, positive values for charging batteries" ([kernel ABI sysfs-class-power](https://github.com/torvalds/linux/blob/master/Documentation/ABI/testing/sysfs-class-power)).
- **Fact:** `getIntProperty`/`getLongProperty` go through `BatteryPropertiesRegistrar.getProperty()` → `mHealthServiceWrapper.getProperty()` ([BatteryService.java](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/services/core/java/com/android/server/BatteryService.java)), i.e. a HAL query on each call. The broadcast carries the last `HealthInfo` snapshot.
- **Hypothesis:** how often the HAL value refreshes is vendor-specific. One app's author claims "the official API goes through a HAL cache, changes every 10–60 s" ([Charge-X SysfsSource.java](https://github.com/xiaoeyv/Charge-X/blob/main/app/src/main/java/com/xiaoeyv/chargex/SysfsSource.java), comment in Chinese). Not verified.

## 2. BatteryManager properties

Source: [BatteryManager reference](https://developer.android.com/reference/android/os/BatteryManager) unless noted.

| Property (id) | API | Unit / meaning | Notes |
|---|---|---|---|
| `BATTERY_PROPERTY_CHARGE_COUNTER` (1) | 21 | µAh, remaining charge | |
| `BATTERY_PROPERTY_CURRENT_NOW` (2) | 21 | µA, instantaneous | "Positive values indicate net current entering the battery from a charge source, negative values indicate net current discharging from the battery." |
| `BATTERY_PROPERTY_CURRENT_AVERAGE` (3) | 21 | µA, averaged | Same sign rule; averaging window "may depend on the fuel gauge hardware". HAL field "Will be 0 if unsupported" ([HealthInfo.aidl](https://android.googlesource.com/platform/hardware/interfaces/+/refs/heads/main/health/aidl/android/hardware/health/HealthInfo.aidl)). |
| `BATTERY_PROPERTY_CAPACITY` (4) | 21 | integer % | |
| `BATTERY_PROPERTY_ENERGY_COUNTER` (5) | 21 | nWh, remaining energy, `long` | Read with `getLongProperty`. |
| `BATTERY_PROPERTY_STATUS` (6) | 26 | `BATTERY_STATUS_*` | 1 unknown, 2 charging, 3 discharging, 4 not charging, 5 full. |
| `BATTERY_PROPERTY_MANUFACTURING_DATE` (7) | — | epoch seconds | `@SystemApi @hide`, requires `BATTERY_STATS`. |
| `BATTERY_PROPERTY_FIRST_USAGE_DATE` (8) | — | epoch seconds | `@SystemApi @hide`, requires `BATTERY_STATS`. |
| `BATTERY_PROPERTY_CHARGING_POLICY` (9) | — | `CHARGING_POLICY_*`: 1 default, 2 adaptive AON, 3 adaptive AC, 4 adaptive longlife | `@SystemApi @hide`, requires `BATTERY_STATS`. |
| `BATTERY_PROPERTY_STATE_OF_HEALTH` (10) | — | % of rated capacity | `@FlaggedApi(FLAG_STATE_OF_HEALTH_PUBLIC)`; not listed in the public reference on 2026-12-18. Without the flag, `BATTERY_STATS` is enforced. |
| `BATTERY_PROPERTY_SERIAL_NUMBER` (11), `PART_STATUS` (12) | — | string / enum | `@SystemApi`, flagged, `BATTERY_STATS`. |

Property ids 7–12 and permission checks: [BatteryManager.java](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/core/java/android/os/BatteryManager.java), [BatteryService.java `BatteryPropertiesRegistrar.getProperty`](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/services/core/java/com/android/server/BatteryService.java).

`BATTERY_STATS` protection level is `signature|privileged|development` ([core/res/AndroidManifest.xml](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/core/res/AndroidManifest.xml)). The shell package holds it ([packages/Shell/AndroidManifest.xml](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/packages/Shell/AndroidManifest.xml)).
**Hypothesis:** because of the `development` flag, `adb shell pm grant <pkg> android.permission.BATTERY_STATS` should work if the app declares the permission (same mechanism as `WRITE_SECURE_SETTINGS`). Not tested.

### Unsupported values (Fact)

| Call | Unsupported / error |
|---|---|
| `getIntProperty` | `Integer.MIN_VALUE` if `targetSdkVersion >= 28`; `0` if `< 28` |
| `getLongProperty` | `Long.MIN_VALUE` |
| `getStringProperty` (API 35) | `null` |
| `computeChargeTimeRemaining()` (API 28) | `-1` (not enough data, or discharging); otherwise ms |

Also treat `0` from `CURRENT_AVERAGE` as "unsupported" (HAL contract above). `0` from `CURRENT_NOW` is ambiguous: idle or unsupported.

## 3. ACTION_BATTERY_CHANGED extras

Sticky broadcast; read it with `registerReceiver(null, IntentFilter(ACTION_BATTERY_CHANGED))`. Fields put by [BatteryService `sendBatteryChangedIntentLocked`](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/services/core/java/com/android/server/BatteryService.java):

| Extra (key) | API | Unit / values |
|---|---|---|
| `EXTRA_LEVEL` / `EXTRA_SCALE` | 5 | level 0..scale; AOSP scale = 100 |
| `EXTRA_STATUS` | 5 | `BATTERY_STATUS_*` |
| `EXTRA_HEALTH` | 5 | 1 unknown, 2 good, 3 overheat, 4 dead, 5 over-voltage, 6 unspecified failure, 7 cold |
| `EXTRA_PLUGGED` | 5 | 0 battery; `AC`=1, `USB`=2, `WIRELESS`=4 (API 17), `DOCK`=8 (API 33) |
| `EXTRA_VOLTAGE` ("voltage") | 5 | mV (filled from `batteryVoltageMillivolts`) |
| `EXTRA_TEMPERATURE` ("temperature") | 5 | tenths of °C (`batteryTemperatureTenthsCelsius`) |
| `EXTRA_TECHNOLOGY` | 5 | String, e.g. "Li-ion" |
| `EXTRA_PRESENT` | 5 | boolean |
| `EXTRA_BATTERY_LOW` | 28 | boolean |
| `EXTRA_CYCLE_COUNT` ("android.os.extra.CYCLE_COUNT") | 34 | int |
| `EXTRA_CHARGING_STATUS` ("android.os.extra.CHARGING_STATUS") | 34 | HAL `BatteryChargingState`: 0 invalid, 1 normal, 2 too cold, 3 too hot, 4 long life, 5 adaptive ([BatteryChargingState.aidl](https://android.googlesource.com/platform/hardware/interfaces/+/refs/heads/main/health/aidl/android/hardware/health/BatteryChargingState.aidl)) |
| `EXTRA_CAPACITY_LEVEL` | 36 | `BATTERY_CAPACITY_LEVEL_*`, -1 unsupported … 5 full |

Units for voltage/temperature come from the HAL field names; the public reference only says "current battery voltage level" / "current battery temperature".

Hidden extras (`@hide`, `@UnsupportedAppUsage(maxTargetSdk = R)`), still put into the intent in the code above:

| Key | Unit | Source field |
|---|---|---|
| `"max_charging_current"` | µA | `maxChargingCurrentMicroamps` |
| `"max_charging_voltage"` | µV | `maxChargingVoltageMicrovolts` |
| `"charge_counter"` | µAh | `batteryChargeCounterUah` |
| `"invalid_charger"` | int | |

- **Fact:** healthd fills `max_charging_*` from the online charger's `current_max` × `voltage_max` (default 5 V if `voltage_max` is missing), picking the highest-power supply ([BatteryMonitor.cpp](https://android.googlesource.com/platform/system/core/+/refs/heads/main/healthd/BatteryMonitor.cpp)). It describes the charger's capability, not the actual input power.
- **Fact:** a Galaxy S24 Ultra on Android 17 reported both fields as 0 ([veilo issue #37](https://github.com/AurelioMo/veilo/issues/37)). Treat them as optional.
- **Hypothesis:** reading an extra by string key is not a non-SDK API call (the hidden-API list restricts the Java field, not the Intent key), so the `maxTargetSdk` restriction should not block it. Vendor HALs may leave the fields at 0.

`isCharging()` (API 23): true when plugged in and the level is going up, or full. Paired with `ACTION_CHARGING` / `ACTION_DISCHARGING`.

## 4. Other APIs

- **PowerMonitor (API 35):** `SystemHealthManager.getSupportedPowerMonitors()` / `getPowerMonitorReadings()` return ODPM rails and modelled consumers; empty list if ODPM is unsupported ([SystemHealthManager reference](https://developer.android.com/reference/android/os/health/SystemHealthManager)). Component energy, not battery current. Used by [tswistak/Battery-Monitor](https://github.com/tswistak/Battery-Monitor).
- Charge counter delta over time gives an independent current estimate (ΔµAh / Δt). Used as fallback in [veilo #37 fix](https://github.com/AurelioMo/veilo/issues/37) and Charge-X.

## 5. sysfs access

- **Fact:** on full-Treble devices, AOSP SELinux has a `neverallow` that stops `coredomain` (which includes `untrusted_app`) from `open`/`read` on `sysfs_batteryinfo`; `shell` is one of the exceptions. Comment: "Platform must not have access to sysfs_batteryinfo, but should do it via health HAL" ([private/domain.te](https://android.googlesource.com/platform/system/sepolicy/+/refs/heads/main/private/domain.te)).
- **Fact:** `shell` is explicitly allowed: `allow shell sysfs_batteryinfo:file r_file_perms;` ([private/shell.te](https://android.googlesource.com/platform/system/sepolicy/+/refs/heads/main/private/shell.te)).
- **Hypothesis:** which files get the `sysfs_batteryinfo` label is set by each device's vendor `genfs_contexts` (no such entry in AOSP `private/genfs_contexts`). Files left with a generic `sysfs` label may still be readable by apps on some devices; that is why Charge-X and Battery-Monitor try sysfs first and fall back. VOLTAGE must treat sysfs as optional.

## 6. Shizuku / ADB shell

Library: `dev.rikka.shizuku:api` + `dev.rikka.shizuku:provider`, latest on Maven Central **13.1.5** ([maven-metadata.xml](https://repo1.maven.org/maven2/dev/rikka/shizuku/api/maven-metadata.xml), published 2023-09-21), license **MIT** ([RikkaApps/Shizuku-API](https://github.com/RikkaApps/Shizuku-API)); repo still active (commits 2026-11-19). The Shizuku server app is Apache-2.0 ([RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku)). `Shizuku.getUid()` returns 2000 for ADB (shell), 0 for root. `UserService` runs app code in a separate shell-uid process.

What shell uid can read:

| Source | Content | Notes |
|---|---|---|
| `dumpsys battery` | AC/USB/Wireless/Dock powered, Max charging current (µA), Max charging voltage (µV), Charge counter, status, health, present, level, scale, voltage (mV), temperature (0.1 °C), technology, Charging state, Charging policy, Capacity level | AOSP output has **no current field** ([BatteryService `dumpInternal`](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/services/core/java/com/android/server/BatteryService.java)); OEMs add their own (Samsung prints "current now", see [veilo #37](https://github.com/AurelioMo/veilo/issues/37)). |
| `cmd battery get [-f] current_now` / `current_average` | µA | Printed only when flag `batteryServiceSupportCurrentAdbCommand()` is on; `-f` forces a HAL update. Same source. |
| `/sys/class/power_supply/*` | raw driver values | Allowed for shell by SELinux (section 5). |
| `BatteryManager` system properties 7–12 | via binder as shell | Shell holds `BATTERY_STATS`. |
| `dumpsys batterystats` | history, per-app usage | Heavy; not for polling. |

`dumpsys batteryproperties`: the service is registered under that name, but `BatteryPropertiesRegistrar` has no `dump()` override in the AOSP code above. **Hypothesis:** it prints nothing useful.

Never call `cmd battery set|unplug|reset|suspend_input` or `dumpsys battery set|unplug|reset` from the app: they freeze or change the battery state seen by the whole system (`set`: "Force a battery property value, freezing battery state").

## 7. Foreground service (Android 14–16)

Rules ([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types), [background start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start), [Android 15 changes](https://developer.android.com/about/versions/15/behavior-changes-15)):

| Type | Fit for continuous battery monitoring |
|---|---|
| `dataSync` | No. Android 15+ (target 35): 6 h total per 24 h, then `onTimeout()`; may not be started from `BOOT_COMPLETED`. Intended for transfers. |
| `health` | No. Needs `HIGH_SAMPLING_RATE_SENSORS` or body-sensor / activity-recognition permissions; intended for fitness apps. |
| `connectedDevice` | No. Needs Bluetooth/USB/NFC/network prerequisites. |
| `systemExempted` | No. Device owner, VPN, exact-alarm holders etc.; misuse is a policy risk. |
| `shortService` | No. ~3 min. |
| **`specialUse`** | **Yes.** "Covers any valid foreground service use cases that aren't covered by the other foreground service types." Needs `FOREGROUND_SERVICE_SPECIAL_USE` and a `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="…"/>` reviewed in Play Console. Not in the Android 15 `BOOT_COMPLETED` block list. |

Other rules:

- Target 31+: no FGS start from background except listed exemptions, among them `BOOT_COMPLETED`/`LOCKED_BOOT_COMPLETED`/`MY_PACKAGE_REPLACED`, user action on a notification/widget, and the user turning off battery optimisation for the app.
- Android 15 `BOOT_COMPLETED` cannot start: `dataSync`, `camera`, `mediaPlayback`, `phoneCall`, `mediaProjection`, `microphone`.
- Play: for target 34+, every FGS type is declared on Play Console App content page with a description, user-impact text and a video link ([Play Help 13392821](https://support.google.com/googleplay/android-developer/answer/13392821)). `specialUse` is allowed "in limited scenarios" and is reviewed.
- Android 16: jobs running while an FGS is active now count against the job runtime quota ([Android 16 changes](https://developer.android.com/about/versions/16/behavior-changes-all)).

Existing apps using `specialUse` for this purpose: Beam, Battery-Monitor; PlusPlusBattery and Charge-X use `dataSync` (see [open-source-analysis.md](open-source-analysis.md)).

## 8. Widgets and broadcasts

- `updatePeriodMillis` "doesn't support values of less than 30 minutes"; 0 disables. For other schedules use WorkManager; the Glance guide gives "every 15 minutes" as the example ([App widgets: advanced](https://developer.android.com/develop/ui/views/appwidgets/advanced)). `AppWidgetProvider` receivers get ~10 s before ANR.
- Glance: `GlanceAppWidget.update()` / `updateAll()` can be called from app code at any time; the guide says to avoid updating every minute when the app isn't awake ([Glance: manage and update](https://developer.android.com/develop/ui/compose/glance/glance-app-widget)). From a running FGS VOLTAGE can push updates on each sample; without it, widget freshness is 15–30 min.
- `ACTION_POWER_CONNECTED` / `DISCONNECTED`, `ACTION_BATTERY_CHANGED`, `ACTION_BATTERY_LOW` are **not** on the implicit-broadcast exception list, so manifest receivers don't get them for target 26+ ([broadcast exceptions](https://developer.android.com/develop/background-work/background-tasks/broadcasts/broadcast-exceptions)). Register them at runtime with `Context.registerReceiver()` or use WorkManager `setRequiresCharging`. `BOOT_COMPLETED` / `LOCKED_BOOT_COMPLETED` are exempt.
