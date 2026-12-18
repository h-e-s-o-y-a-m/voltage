# Architecture

## Modules

| Module | Type | Contents |
|---|---|---|
| `:core:model` | Kotlin | Data types: `Measurement`, `BatterySnapshot`, `DeviceCapabilities`, sessions, samples, capacity estimates. No Android dependencies. |
| `:core:domain` | Kotlin | Pure logic: current normalization, power math, charging classifier, session statistics, time and capacity estimates, health, analytics, insights, diagnostics. |
| `:core:data` | Android library | Platform reading (`BatteryReader`), capability probe, providers, OEM adapters, USB-C meter interface, Room history, session recorder, export and restore, settings (DataStore). |
| `:core:designsystem` | Android library | Theme, palette, typography, panels, power gauge, line and bin charts. |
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
   LiveTelemetry            SessionRecorderService          SnapshotWorker        Widgets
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
| `PowerConnectionReceiver` | Plug, unplug, boot, app update | Event | Opens and closes sessions without detailed samples. Starts detailed recording if it is on. |
| `SessionRecorderService` | Charging with detailed recording on | 5 s (1 s with high resolution) | Foreground service of type `specialUse`. Optional partial wake lock while on a charger, 12 h safety limit. Also raises alerts. |
| `SnapshotWorker` | Every 30 min while background snapshots are on (default) | One reading | Discharge history, session repair after missed broadcasts, widget refresh, deletes discharge samples older than 60 days. |
| `LiveTelemetry` | A screen that needs it is visible | 1 s | Reference-counted; stops when no screen needs it. |

Sessions reconnected within 30 s are merged. If Android blocks starting the service from the background, the app records that and asks the user to open it while charging.

## USB-C meter interface

`ExternalPowerMeter` ([ExternalPowerMeter.kt](../core/data/src/main/kotlin/io/github/hesoyam/battery/data/external/ExternalPowerMeter.kt)) defines charger input voltage, current and power readings. `BatteryDataProvider` puts a reading younger than 5 s into `BatterySnapshot.input` with source `EXTERNAL_METER`. `ExternalMeterRegistry` has no drivers yet.

## Backup exclusion

`allowBackup="false"` and [data_extraction_rules.xml](../app/src/main/res/xml/data_extraction_rules.xml) keep history out of cloud backup and device transfer. The app has no `INTERNET` permission.
