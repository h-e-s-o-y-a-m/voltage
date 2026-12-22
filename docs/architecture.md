# Architecture

## Modules

| Module | Type | Contents |
|---|---|---|
| `:core:model` | Kotlin | Data types: `Measurement`, `BatterySnapshot`, `DeviceCapabilities`, sessions, samples, capacity estimates. No Android dependencies. |
| `:core:domain` | Kotlin | Pure logic: current normalization, power math, charging classifier, session statistics, time and capacity estimates, health, analytics, insights, diagnostics. |
| `:core:data` | Android library | Platform reading (`BatteryReader`), capability probe, providers, OEM adapters, USB-C meter interface, Room history, session recorder, export and restore, settings (DataStore). |
| `:core:designsystem` | Android library | Theme, palette, typography, shared components, landscape, line and bin charts. |
| `:app` | Application | Screens, view models, live telemetry, foreground recording service, receivers, WorkManager, notifications, widgets, Shizuku reader. |

Kotlin packages are brand-neutral (`io.github.hesoyam.battery.*`); the product name and application id are set in [gradle.properties](../gradle.properties).

## Data flow

```
ACTION_BATTERY_CHANGED + BatteryManager ──► BatteryReader ──► RawBatteryReading
                                                                  │
                        CapabilityRepository (unit, sign, support)│
                                                                  ▼
                  Providers (status, current, voltage, …) ──► BatterySnapshot (Measurements)
                  ExternalMeterRegistry (charger input) ─────────┘
                                                                  │
         ┌─────────────────────────────┬──────────────────────────┼──────────────────┐
         ▼                             ▼                          ▼                  ▼
   LiveTelemetry            SessionRecorderService          SnapshotWorker,       Widgets
         │                             │                    ChargingWorker
         │                             │                          │
         ▼                             ▼                          ▼
   Now, Live monitor,        SessionRecorder ──► Room ◄── session repair, discharge history
   Diagnostics, Lab                             │
                                                ▼
                         AnalyticsRepository (curves, health, rates) ──► History, Health, Analyzer
```

## Recording

| Mechanism | When | Rate | Notes |
|---|---|---|---|
| `PowerConnectionReceiver` | Plug, unplug, boot, app update | Event | Opens and closes sessions without detailed samples. Starts detailed recording if it is on. Registered in the manifest and, while the process is alive, at runtime. |
| `ChargingWorker` | Every 15 min while Android reports the battery as charging | One reading | Opens a session if the plug event did not arrive and starts detailed recording if it is on. Adds the reading to a session that is already open. |
| `SessionRecorderService` | Charging with detailed recording on | 5 s (1 s with high resolution) | Foreground service of type `specialUse`. Optional partial wake lock while on a charger, 12 h safety limit. Also raises alerts. |
| `SnapshotWorker` | Every 30 min while background snapshots are on (default) | One reading | Discharge history, session repair after missed broadcasts, widget refresh, deletes discharge samples older than 60 days. |
| `LiveTelemetry` | A screen that needs it is visible | 1 s | Reference-counted; stops when no screen needs it. |

Android does not deliver plug and unplug events to manifest receivers of background apps: they are not on the list of [broadcast exceptions](https://developer.android.com/develop/background-work/background-tasks/broadcasts/broadcast-exceptions). The runtime receiver works only while the process is alive, and Android can hold events back from a cached process. `ChargingWorker` covers this gap, but it can start late because Android batches background jobs, and vendor limits can block it: in a test with simulated charging on an Honor BVL-N49 with default settings, no session was opened while the app was in the background. The Background work screen leads to the settings that lift these limits.

If the charger is removed unnoticed, the session is closed at its last sample the next time the app checks the battery (Now screen, `SnapshotWorker`, boot or app update). If a charger is connected again before that check, both charges end up in one session.

Sessions reconnected within 30 s are merged. If Android blocks starting the service from the background, the app records that and asks the user to open it while charging.

## USB-C meter interface

`ExternalPowerMeter` ([ExternalPowerMeter.kt](../core/data/src/main/kotlin/io/github/hesoyam/battery/data/external/ExternalPowerMeter.kt)) defines charger input voltage, current and power readings. `BatteryDataProvider` puts a reading younger than 5 s into `BatterySnapshot.input` with source `EXTERNAL_METER`. `ExternalMeterRegistry` has no drivers yet.

## Backup exclusion

`allowBackup="false"` and [data_extraction_rules.xml](../app/src/main/res/xml/data_extraction_rules.xml) keep history out of cloud backup and device transfer. The app has no `INTERNET` permission.
