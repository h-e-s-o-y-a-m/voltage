# Battery data sources

Where each number in the app comes from, how it is normalized, and what the app shows when a phone does not report it. Platform background: [Android battery APIs](research/android-battery-apis.md). Vendor behaviour and tested devices: [OEM notes](research/oem-notes.md).

## Every value carries its origin

Each reading is a `Measurement` ([Measurement.kt](../core/model/src/main/kotlin/io/github/hesoyam/battery/model/Measurement.kt)) with:

| Field | Meaning |
|---|---|
| `source` | `BATTERY_MANAGER`, `BATTERY_BROADCAST`, `OEM_INTERFACE`, `SYSTEM_RESOURCES`, `PRIVILEGED_SHELL`, `EXTERNAL_METER`, `USER_INPUT`, `CALCULATED`, `HISTORY`, `PREDICTION`, `BUILD_INFO` |
| `confidence` | `CONFIRMED`, `ESTIMATED`, `POSSIBLE` (weak evidence) or `UNKNOWN` |
| `availability` | Why a value is missing: not supported, requires privilege, requires an external meter, still collecting, not applicable, read error |

A missing value is never shown as `0`; the UI shows the availability reason instead.

## Values and their sources

| Value | Source | Notes |
|---|---|---|
| Level, status, plug type, health, technology, temperature, voltage | `ACTION_BATTERY_CHANGED` sticky broadcast | Voltage is normalized to mV (some devices report volts). Temperature `0` or out of range counts as missing. |
| Current now / average | `BatteryManager.BATTERY_PROPERTY_CURRENT_NOW` / `CURRENT_AVERAGE` | Normalized to mA as described in [Current normalization](#current-normalization). `0` from `CURRENT_AVERAGE` and `Int.MIN_VALUE`, `Int.MAX_VALUE`, `Long.MIN_VALUE` mean unsupported; values above 30 A are discarded as read errors. |
| Charge counter | `BATTERY_PROPERTY_CHARGE_COUNTER` | µAh, or mAh on devices that report current in mA. |
| Energy counter | `BATTERY_PROPERTY_ENERGY_COUNTER` | nWh. Most phones do not report it. |
| Cycle count | `EXTRA_CYCLE_COUNT` (Android 14+) | Shown only when present. |
| Android time to full | `BatteryManager.computeChargeTimeRemaining()` | Shown only while charging. |
| Charger max current and voltage | `max_charging_current` / `max_charging_voltage` broadcast extras | Values the charger advertises, not measurements. |
| Design capacity | The user's value from Settings if set; otherwise `power_profile.xml` (`battery.capacity`), then the internal `PowerProfile` class | System values of 1000 mAh or less are rejected as placeholders. |
| Battery-side power | `CALCULATED`: voltage × current | Power into or out of the battery. Never labelled as charger input power. |
| Charger input power | External USB-C meter | Public Android APIs do not expose it. Meters plug in through `ExternalPowerMeter` ([ExternalPowerMeter.kt](../core/data/src/main/kotlin/io/github/hesoyam/battery/data/external/ExternalPowerMeter.kt)); no meter is supported yet, so the app shows "Needs a USB-C meter". |
| Kernel `power_supply` values | Shizuku (optional) | Whitelisted read-only files under `/sys/class/power_supply`, shown raw in Charging Lab, including charger input voltage and current where the phone exposes them. They are not used to compute input power. |

## Current normalization

`CURRENT_NOW` is documented in µA, positive while charging. Some phones report mA instead. The capability probe ([CapabilityRepository.kt](../core/data/src/main/kotlin/io/github/hesoyam/battery/data/capabilities/CapabilityRepository.kt)) decides:

- **Unit.** Median |raw| below 10 000 means mA, otherwise µA. Readings taken while a full battery sits on a charger are ignored: such a battery trickles a few mA, and 7 000 µA would look like 7 A in mA.
- **Sign.** From readings while unplugged: if at least 80 % are positive, the sign is inverted. While charging below 95 %, a provisional sign is recorded with `POSSIBLE` confidence.
- **Support.** All zeros or a frozen value while the battery is full on a charger leave the property untested rather than unsupported. The first non-zero `CURRENT_NOW` reading marks it as supported.
- **Learning.** Live readings, at most one per 10 s, refine the result once 12 have been collected. The sign becomes `CONFIRMED` after 12 readings while unplugged; the unit becomes `CONFIRMED` after 30.

A current value is `CONFIRMED` when the unit is known and the sign is confirmed, otherwise `ESTIMATED`. In Settings, users can force the sign and enable a ×2 multiplier for phones that report the current of one of two cells (some OnePlus, OPPO and realme models).

## Charging classification

[ChargingClassifier.kt](../core/domain/src/main/kotlin/io/github/hesoyam/battery/domain/power/ChargingClassifier.kt) labels each charge with a reason:

- Wireless charging is reported as such; the fast and slow rules do not apply to it.
- Fast: the charger advertises more than 5.5 V (`max_charging_voltage`, `ESTIMATED`), or battery-side power exceeds 15 W, the USB-C default ceiling (`ESTIMATED`).
- Slow: USB at or below 2.5 W below 80 % (`ESTIMATED`), or under half of this phone's typical power at that level (`POSSIBLE`).
- Never slow at or above 80 %: the constant-voltage phase lowers power by design.

## Capacity and health

A session yields a capacity estimate when it was recorded in detail, added at least 20 %, has no gap over 5 minutes and its average temperature is between 10 and 45 °C. Capacity = charge added (charge counter delta, or integrated current) ÷ level gained. Battery health uses the weighted median of the last 10 estimates and needs at least 3. A degradation trend appears after 60 days and 6 estimates. All of this is `ESTIMATED`: Android has no universal API for the real remaining capacity.
