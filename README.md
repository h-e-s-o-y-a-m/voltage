<div align="center">

<img src="docs/screenshots/icon.png" width="112" alt="">

# VOLTAGE

**Charging power, charge history and battery health on Android**

[![CI](https://github.com/h-e-s-o-y-a-m/voltage/actions/workflows/ci.yml/badge.svg)](https://github.com/h-e-s-o-y-a-m/voltage/actions/workflows/ci.yml)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-5A3A80)
[![License: Apache 2.0](https://img.shields.io/badge/license-Apache_2.0-D9607A)](LICENSE)

**English** · [Русский](README.ru.md)

<img src="docs/screenshots/en/hero.webp" alt="History, Now and Battery health screens">

</div>

VOLTAGE measures the power that goes into the battery, keeps a history of your charges and estimates how much of its original capacity the battery still holds. The "Estimated" tag marks values the app is less sure about. If the phone does not report something, the app shows "Not available" instead of a made-up number.

## Screens

| Live monitor | Session | Compare sessions | Power analyzer |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/en/live.webp" width="220" alt="Live monitor"> | <img src="docs/screenshots/en/session.webp" width="220" alt="Session"> | <img src="docs/screenshots/en/compare.webp" width="220" alt="Compare sessions"> | <img src="docs/screenshots/en/analyzer.webp" width="220" alt="Power analyzer"> |

| Charging Lab | Diagnostics | Settings | Now, light theme |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/en/lab.webp" width="220" alt="Charging Lab"> | <img src="docs/screenshots/en/diagnostics.webp" width="220" alt="Diagnostics"> | <img src="docs/screenshots/en/settings.webp" width="220" alt="Settings"> | <img src="docs/screenshots/en/light.webp" width="220" alt="Now, light theme"> |

Screenshots show demo data.

| Screen | What you get |
|---|---|
| **Now** | Power, current, voltage and temperature of the battery; whether charging is fast or slow and why; time to full or empty |
| **Live monitor** | Charts updated every second, for the last 1, 5, 15 or 60 minutes or the whole session |
| **History** | Charging sessions with duration, level gained, energy, power and temperature. Any two can be compared |
| **Battery health** | Estimated capacity and the reliability of the estimate, after three detailed sessions that each added at least 20%. Cycle count where Android reports it |
| **Diagnostics** | Checks of the last minutes of charging, with recommendations |
| **Charging Lab** | Power analyzer: power by charge level and temperature. Comparison of chargers that you name on the session page. Raw system values and what this phone supports |
| **Settings** | Recording; alerts for charge level, overheating and the end of charging; theme; current correction; CSV export; JSON backup and restore |

### How to read the power chart

Battery power is drawn as a mountain ridge. Left to right is the charge level from 0 to 100%, the height is power.

- The close ridge is the current charge.
- The distant ridge is your usual power, taken from recorded sessions.
- The sun marks the current charge level. When the phone runs on battery, a moon takes its place.

In History every session recorded in detail has its own ridge on the same scale, so fast and slow charges are easy to tell apart. On Battery health the ridge is capacity over time.

### Widgets

<img src="docs/screenshots/en/widgets.webp" alt="Three widgets: small, medium and large">

The small widget shows the charge level and status. The medium one adds power and temperature, the large one also shows current and the charge level over the last 3 hours.

## What it cannot measure

> [!IMPORTANT]
> VOLTAGE shows the power that goes into the battery, not what the charger delivers: Android does not report charger output. The app does not work with USB-C meters.

Some phones do not report battery current. On them the app shows level, voltage and temperature, but no power.

On some phones Charging Lab can also show the charger's raw voltage and current. This needs the separate [Shizuku](https://shizuku.rikka.app/) app.

## Privacy

The app has no internet permission, no accounts and no analytics. History stays on the phone and is not included in cloud backup or device transfer. To move it to another phone, use the JSON backup.

## Install

1. Download `voltage-release.apk` from the [latest release](https://github.com/h-e-s-o-y-a-m/voltage/releases/latest) and open it on a phone with Android 8.0 or newer. If Android asks, allow installing apps from this source.
2. On first launch, tap **Turn on detailed recording** and allow notifications. Without detailed recording the app saves only the start and end of each charge: no power curves, capacity estimate, charger comparison or alerts. While the phone charges, a notification stays visible.
3. Open **Settings → Keep recording reliable** and turn off battery optimisation for the app. Otherwise Android may not tell it that a charger was connected. On Honor, Huawei, Xiaomi, Samsung, OnePlus, OPPO, realme and vivo, also allow auto-launch and background activity.

The 100% and overheating alerts are on from the start; the others are turned on in Settings. The app is in English and Russian and follows the phone's language.

## Build

You need JDK 21 to run Gradle, JDK 17 for the Kotlin modules, and Android SDK Platform 37.2 (`platforms;android-37.2`).

```bash
./gradlew assembleDebug
```

The APK is in `app/build/outputs/apk/debug`. It has its own application id and installs next to the release. Checks before a pull request and release signing: [CONTRIBUTING](CONTRIBUTING.md).

## Documentation

- [Changelog](CHANGELOG.md)
- [Battery data sources](docs/battery-data-sources.md): where each number comes from
- [Battery data quirks by phone maker](docs/research/oem-notes.md)
- [Architecture](docs/architecture.md)
- [Design system](docs/design-system.md)
- [Testing](docs/testing.md)

## License

[Apache License 2.0](LICENSE)
