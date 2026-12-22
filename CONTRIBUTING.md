# Contributing

## Before a pull request

```bash
./gradlew test lintDebug assembleDebug
```

CI runs the same checks on pushes to `main` and on pull requests.

## Rules

- No fake data in production code; test fixtures belong in test source sets.
- Every value shown to the user follows [battery data sources](docs/battery-data-sources.md): it has a source and confidence, and a missing value shows its reason, never `0`.
- Battery-side power is never labelled as charger input power.
- New user-facing strings go into a table in [tools/i18n](tools/i18n) (key, English, Russian); then run `python3 tools/i18n/gen.py`. Do not edit `strings.xml` by hand.
- Device-specific behaviour goes into an OEM adapter ([OemAdapter.kt](core/data/src/main/kotlin/io/github/hesoyam/battery/data/oem/OemAdapter.kt)) and into [OEM notes](docs/research/oem-notes.md) with the tested model and Android version.
- A fix for behaviour seen on a real device comes with a regression test using the observed raw values, like [CapabilityProbeTest.kt](core/data/src/test/kotlin/io/github/hesoyam/battery/data/CapabilityProbeTest.kt).
- Instrumented tests: [testing](docs/testing.md#instrumented-tests-on-a-phone).

## Commits

Short imperative subject, body explaining why. One logical change per commit.

## Release signing

`./gradlew :app:assembleRelease` signs the APK with the key described in `keystore.properties` in the project root, which git ignores, or in environment variables:

| `keystore.properties` | Environment variable |
|---|---|
| `storeFile` | `VOLTAGE_KEYSTORE` |
| `storePassword` | `VOLTAGE_KEYSTORE_PASSWORD` |
| `keyAlias` | `VOLTAGE_KEY_ALIAS` |
| `keyPassword` | `VOLTAGE_KEY_PASSWORD` |

Without a keystore path the debug key is used. A build signed with a different key does not install over an existing one.
