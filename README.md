# VOLTAGE

Android app that shows what your battery and charger actually do. Every number shows where it came from and how reliable it is; when the phone does not report something, the app says so instead of showing a made-up value.

| Now | Live monitor | History | Battery health |
|---|---|---|---|
| ![Now](docs/screenshots/now.png) | ![Live monitor](docs/screenshots/live.png) | ![History](docs/screenshots/history.png) | ![Battery health](docs/screenshots/health.png) |

| Charging Lab | Power analyzer | Diagnostics | Settings |
|---|---|---|---|
| ![Charging Lab](docs/screenshots/lab.png) | ![Power analyzer](docs/screenshots/analyzer.png) | ![Diagnostics](docs/screenshots/diagnostics.png) | ![Settings](docs/screenshots/settings.png) |

Screenshots show demo data.

## What it does

| Screen | What you get |
|---|---|
| Now | Battery-side power, current, voltage, temperature, charging state with the reason, time to full or empty; power by charge level compared with your usual power |
| Live monitor | 1-second charts of power, current, voltage and temperature over 1, 5, 15, 60 minutes or the whole session |
| History | Charging sessions with duration, level gained, energy, average and peak power, temperature; comparison of two sessions |
| Battery health | Capacity estimated from your charging sessions, reliability of the estimate, cycle count where Android reports it |
| Diagnostics | Checks over the last minutes of charging, with recommendations |
| Charging Lab | Raw platform values, what this phone supports, power by charge level and temperature, charger comparison, optional kernel values via Shizuku |
| Settings | Recording, alerts at 80/90/100 %, overheat and charging complete, theme, calibration, CSV and JSON export, restore |

Three home-screen widgets. The small one shows the charge level and state, the medium one adds battery-side power and temperature, the large one also shows current and the charge level over the last 3 hours.

## What it cannot measure

Charger input power. Android reports current into the battery, not what the charger delivers. Input power needs a USB-C meter; the code has an extension point for meters, but no meter is supported yet. How each value is obtained and normalized: [battery data sources](docs/battery-data-sources.md).

## Install

Requires Android 8.0 (API 26) or newer. Download `voltage-release.apk` from the [latest release](https://github.com/h-e-s-o-y-a-m/voltage/releases) and install it, for example:

```bash
adb install -r voltage-release.apk
```

CI artifacts contain a debug build. It has a separate app id and installs alongside the release.

To get charging curves, capacity estimates and charger comparison, turn on Settings → Detailed charging sessions (also offered on first launch). While the phone charges, a notification is visible. Alerts also work only with this setting on. On Honor, Huawei, Xiaomi, Samsung and similar skins, open Settings → Keep recording reliable and allow background activity.

## Build

Requires JDK 21 and Android SDK Platform 37.2 (`platforms;android-37.2`).

```bash
./gradlew assembleDebug
```

Tests and lint: [testing](docs/testing.md).

Release builds are signed with the key from `keystore.properties` or the `VOLTAGE_KEYSTORE`, `VOLTAGE_KEYSTORE_PASSWORD`, `VOLTAGE_KEY_ALIAS`, `VOLTAGE_KEY_PASSWORD` environment variables; without them the debug key is used. Keys are never committed.

## Documentation

- [Architecture](docs/architecture.md)
- [Battery data sources](docs/battery-data-sources.md)
- [Testing](docs/testing.md)
- [Design system](docs/design-system.md)
- [OEM notes](docs/research/oem-notes.md)
- [Product strategy and research](docs/product-strategy.md)

## Privacy

No internet permission, no accounts, no analytics. History stays on the phone and is excluded from cloud backup and device transfer. Data leaves the app only in files you export.

## License

[Apache License 2.0](LICENSE).
