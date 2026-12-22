# Testing

## Test suites

| Suite | Location | Runs on | Command |
|---|---|---|---|
| Domain unit tests | `core/domain/src/test` | JVM | `./gradlew :core:domain:test` |
| Data tests (Robolectric) | `core/data/src/test` | JVM | `./gradlew :core:data:testDebugUnitTest` |
| App tests: navigation, view models, widget refresh, alerts, components, spoken text, EN/RU string parity (Robolectric, Compose) | `app/src/test` | JVM | `./gradlew :app:testDebugUnitTest` |
| Real-device telemetry (instrumented) | `core/data/src/androidTest` | Phone | [Instrumented tests on a phone](#instrumented-tests-on-a-phone) |
| Android Lint | — | JVM | `./gradlew lintDebug` |

`./gradlew test lintDebug` runs everything except instrumented tests. CI runs the same and uploads the debug APK.

### Reference screenshots

`ComponentsUiTest` captures design-system components in dark and light themes with Roborazzi. Screenshots are written to [app/src/test/screenshots](../app/src/test/screenshots) only when recording is requested:

```bash
./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true
```

CI does not compare screenshots.

## Instrumented tests on a phone

`RealDeviceTelemetryTest` reads the sticky battery broadcast, runs the capability probe and checks that values are physically plausible. It logs raw values under the tag `RealTelemetry`.

`connectedAndroidTest` targets every connected device, so install and run on one device by serial:

```bash
./gradlew :core:data:assembleDebugAndroidTest
```

```bash
adb -s <serial> install -r -t core/data/build/outputs/apk/androidTest/debug/data-debug-androidTest.apk
```

```bash
adb -s <serial> shell am instrument -w io.github.hesoyam.battery.data.test/androidx.test.runner.AndroidJUnitRunner
```

On Honor BVL-N49 a full run stalls after two tests; each test passes when run on its own with `-e class io.github.hesoyam.battery.data.RealDeviceTelemetryTest#<method>`.

## Manual checks with a charger

1. Turn on Settings → Detailed charging sessions, plug in at 20–60 % and charge until the level has risen by at least 20 %.
2. Now and Live monitor show positive battery-side power and current; the chart updates.
3. Unplug: the session appears in History with duration, level gained, average and peak power.
4. The session page shows a capacity estimate. Battery health shows estimated capacity after 3 such sessions.
5. Repeat with a different charger, name both on their session pages and compare them in Charging Lab → Charger comparison.
