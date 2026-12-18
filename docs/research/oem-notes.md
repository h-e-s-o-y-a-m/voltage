# OEM quirks in battery data

Reader: VOLTAGE developers writing unit/sign normalisation and device-specific handling.
Researched 2026-12-18. Platform contract (units, sentinels, SELinux, Shizuku) is in [android-battery-apis.md](android-battery-apis.md).

Labels: **Fact** = stated in the cited source (code, issue with raw values, vendor page). **Report** = user/developer claim without raw data. **Hypothesis** = inference, needs on-device check. Nothing here was measured on a device for this research.

## Tested devices

Observed by the app's capability probe and instrumented tests on 2026-12-18.

| Device | Android | `CURRENT_NOW` unit | Sign | Other |
|---|---|---|---|---|
| Honor BVL-N49 | 17 (API 37) | mA | standard (+ = charging) | Charge counter in mAh; energy counter not supported; cycle count reported; design capacity 5600 mAh from power profile |
| Xiaomi 15 (24129PN74G) | 16 (API 36) | µA (a 7 000 trickle at 100 % cannot be 7 A) | not determined: the device stayed full on a charger | At 100 % on a charger reports 0 and 7 000–8 000 µA trickle, occasionally 248 000; `CURRENT_AVERAGE` not supported; design capacity 5240 mAh |
| Xiaomi 17 (25113PN0EG) | 16 (API 36) | not determined | not determined: the device stayed full on a charger | Charge counter in µAh; `CURRENT_AVERAGE` not supported; design capacity 6330 mAh |
| Motorola edge 50 fusion | 15 (API 35) | not determined | not determined: the device stayed full on a charger | Charge counter in µAh; `CURRENT_AVERAGE` not supported; design capacity 5000 mAh |

## 1. Why quirks exist

The AOSP health HAL passes `current_now` from the kernel driver to apps without scaling ([healthd BatteryMonitor.cpp](https://android.googlesource.com/platform/system/core/+/refs/heads/main/healthd/BatteryMonitor.cpp)). Whatever unit and sign the vendor driver uses reaches `BATTERY_PROPERTY_CURRENT_NOW`. The contract is µA, positive = charging ([BatteryManager reference](https://developer.android.com/reference/android/os/BatteryManager), [kernel ABI](https://github.com/torvalds/linux/blob/master/Documentation/ABI/testing/sysfs-class-power)).

## 2. Current in mA instead of µA

| Vendor / device | Evidence | Level |
|---|---|---|
| Samsung Galaxy S24 Ultra (SM-S928B), Android 17 / One UI 9 | `dumpsys battery`: "current now 1464 mA"; sysfs `current_now` = 1475 while charge counter rose ≈ 1.48 A; `max_charging_current/voltage` = 0 | Fact — [veilo #37](https://github.com/AurelioMo/veilo/issues/37) |
| Samsung Galaxy Tab Pro 10.1 (SM-T520), sec-battery driver | 281 mA draw read as `current_now = -281` | Fact — [nyx-modules PR #24](https://github.com/webOS-ports/nyx-modules/pull/24) |
| Samsung (all) | BatteryTile skips the /1000 step when `Build.MANUFACTURER == "samsung"` | Report (code comment) — [TileTextFormatter.java](https://github.com/Solarphlare/BatteryTile/blob/master/app/src/main/java/com/cominatyou/batterytile/standalone/preferences/TileTextFormatter.java) |
| "Samsung (and a few other vendors)" | DroidDeck treats \|value\| < 10 000 as mA | Report — [DroidDeck PR #820](https://github.com/Droid-Deck/DroidDeck/pull/820) |
| OPPO / OnePlus / realme (OPlus) | Code comment: AOSP is µA, OPPO family measured as mA | Report (code comment, Chinese) — [Charge-X Sampler.java](https://github.com/xiaoeyv/Charge-X/blob/main/app/src/main/java/com/xiaoeyv/chargex/Sampler.java) |
| Huawei Kirin 980 | `/sys/class/power_supply/battery/current_now` treated as mA (×1000) | Report (code) — [Battery-Monitor BatteryCurrent.kt](https://github.com/tswistak/Battery-Monitor/blob/master/app/src/main/kotlin/codes/swistak/batterymonitor/monitoring/BatteryCurrent.kt) |

Heuristics used by others (none is reliable alone; the nyx PR argues the unit cannot be inferred from one reading):

- Threshold: \|I\| < 10 000 → mA (DroidDeck, AccA calibration over 11 samples, [AccA Acc.kt](https://github.com/MatteCarra/AccA/blob/develop/app/src/main/java/mattecarra/accapp/acc/Acc.kt)); \|I\| ≥ 16 000 → µA ([acc batt-interface.sh](https://github.com/VR-25/acc/blob/dev/install/batt-interface.sh)).
- Plausibility by status: pick ×1/×10/×100/×1000 so charging ≥ 500 mA and discharging ≥ 100 mA, skip above 90 % while charging ([Battery-Monitor BatteryCurrentMultiplierDetector.kt](https://github.com/tswistak/Battery-Monitor/blob/master/app/src/main/kotlin/codes/swistak/batterymonitor/monitoring/BatteryCurrentMultiplierDetector.kt)).
- Cross-check with charge counter delta (ΔµAh/Δt) over ~20 s (Charge-X; veilo fix).
- User setting: multiplier and invert switch (Beam, PlusPlusBattery, Battery-Monitor).

## 3. Sign

- **Report:** "some ROMs report `current_now` as an absolute value, the sign can't be trusted"; Charge-X forces discharge sign when unplugged ([Sampler.java](https://github.com/xiaoeyv/Charge-X/blob/main/app/src/main/java/com/xiaoeyv/chargex/Sampler.java)).
- Beam ships a user "invert current" switch ([Battery.kt](https://github.com/montafra/beam/blob/master/app/src/main/java/montafra/beam/Battery.kt)); Battery-Monitor derives the sign from `EXTRA_STATUS` (charging → positive expected) and stores the correction.
- **Unverified:** the brief's "Samsung, some Xiaomi report inverted sign". No primary source (raw values) found. The Samsung examples above have the AOSP sign (negative on discharge, positive while charging).
- **Hypothesis:** while plugged in at 100 % or under heavy load, net battery current can legitimately be negative while `status` = charging. Sign correction should be learned from clear cases (unplugged + discharging), not applied per sample.

## 4. Update rate

- **Report:** CURRENT_NOW via the HAL changes only every 10–60 s on some devices; sysfs is per-second ([Charge-X SysfsSource.java](https://github.com/xiaoeyv/Charge-X/blob/main/app/src/main/java/com/xiaoeyv/chargex/SysfsSource.java)). No device list given.
- **Hypothesis:** VOLTAGE should detect "stuck" values (identical readings over N samples) and show the data age rather than a flat line.

## 5. Dual-cell phones

- **Fact (hardware):** OnePlus 8T splits its battery into two 2250 mAh cells for 65 W charging; AccuBattery support: "the most apparent issue is that the device reports half of the charge current" ([OnePlus forum thread](https://forums.oneplus.com/threads/accubattery-shows-50-battery-health-on-brand-new-oneplus-8t-first-charge.1330247/)).
- **Fact (code):** PlusPlusBattery has a "dual battery" toggle that multiplies power `I × V` by 2 ([BatteryInfoRepository.kt](https://github.com/dijia1124/PlusPlusBattery/blob/dev/app/src/main/java/com/dijia1124/plusplusbattery/data/repository/BatteryInfoRepository.kt)); in root mode it sums two cell voltages from OPlus `bcc_parms`.
- **Hypothesis:** two variants exist and look the same in `I × V`: (a) series 2S pack, `voltage` reports one cell (~4 V) while current is pack current; (b) parallel cells, current reports one cell. Both give ≈ half the real power. Charge counter / capacity can also be half. VOLTAGE cannot tell them apart from public APIs → user setting "dual-cell: ×2 power" plus a hint when \|P\| at fast charge is implausibly low for the detected charger.
- Affected families named in sources: OnePlus 8T (forum), OnePlus/OPPO/realme in general (PlusPlusBattery). Honor/Huawei dual-cell models: not verified.

## 6. sysfs paths seen in other apps

All of these need root or shell on most modern devices (SELinux, see [android-battery-apis.md](android-battery-apis.md)); untrusted apps can read them only where the vendor left a generic label.

| Path | Content | Seen in |
|---|---|---|
| `/sys/class/power_supply/battery/{current_now,voltage_now,charge_counter,charge_full,charge_full_design,cycle_count,temp,status,health,uevent}` | standard ABI (µA, µV, µAh) | Charge-X, acc, healthd |
| `/sys/class/power_supply/usb/{current_max,voltage_max,input_current_limit,voltage_now}` | charger side | healthd reads `current_max`/`voltage_max`; acc |
| `/sys/class/power_supply/{bms,rt*-charger}/current_now` | alternative current nodes | [acc batt-interface.sh](https://github.com/VR-25/acc/blob/dev/install/batt-interface.sh) |
| `/sys/class/oplus_chg/battery/{battery_rm,battery_fcc,battery_soh,vbat_uv,battery_sn,battery_manu_date}` | OPlus gauge (root) | [PlusPlusBattery README](https://github.com/dijia1124/PlusPlusBattery) |
| `/sys/class/hw_power/coul/coul_data/{gaugelog_head,gaugelog}`, `/sys/class/hw_power/soh/soh_data` | Huawei coulometer, SoH | [Battery-Monitor OtherHuawei.kt](https://github.com/tswistak/Battery-Monitor/blob/master/app/src/main/kotlin/codes/swistak/batterymonitor/advancedstats/oem/providers/OtherHuawei.kt) |
| `/sys/devices/platform/huawei_charger/enable_charger` | charge switch (write, root) | [acc ctrl-files.sh](https://github.com/VR-25/acc/blob/dev/install/ctrl-files.sh) |

## 7. Honor and Huawei

### Background restrictions

- [dontkillmyapp.com/huawei](https://dontkillmyapp.com/huawei): worst rating (5). PowerGenie (EMUI 9+) kills apps outside a fixed whitelist; users can't add apps; "App launch" must be set to manual with all toggles on; Startup manager must allow the app. The site has **no separate Honor/MagicOS page** ([index](https://dontkillmyapp.com/)); Beam and Battery-Monitor map Honor to the Huawei guidance.
- Honor settings screens are in package `com.hihonor.systemmanager` (activities `power.ui.HwPowerManagerActivity`, `appcontrol.activity.StartupAppControlActivity`, `startupmgr.ui.StartupNormalAppListActivity`), Huawei in `com.huawei.systemmanager` ([Battery-Monitor BackgroundSettingsNavigator.kt](https://github.com/tswistak/Battery-Monitor/blob/master/app/src/main/kotlin/codes/swistak/batterymonitor/diagnostics/BackgroundSettingsNavigator.kt), [Beam VendorBatterySettings.kt](https://github.com/montafra/beam/blob/master/app/src/main/java/montafra/beam/VendorBatterySettings.kt)). Component names change between OS versions → launch inside `try/catch`, fall back to app details settings.
- **Hypothesis:** MagicOS 8 (Android 14) still applies Huawei-style "App launch" management. Not verified on MagicOS.

### BatteryManager behaviour

- Huawei Kirin 980: `battery/current_now` in mA (table in section 2). Battery-Monitor reads `fcp_status`, `scp_status` from power_supply on these devices (field names only).
- **Hypothesis:** `scp_status` / `fcp_status` relate to Huawei SuperCharge Protocol / Fast Charge Protocol. Not documented publicly.
- Honor on Snapdragon (Magic6 Pro): **no source found** for units, sign or update rate of `CURRENT_NOW`, for SuperCharge visibility to apps, or for extra sysfs nodes. Must be measured.

### Honor Magic6 Pro

Specs from [Honor UK product page](https://www.honor.com/uk/phones/honor-magic6-pro/) (fetched 2026-12-18; the spec page renders values by script and could not be read directly):

- Battery: 5600 mAh typical / 5500 mAh rated, silicon-carbon, built-in HONOR E1 power chip.
- Charging: 80 W HONOR Wired SuperCharge (with the original charger), 66 W HONOR Wireless SuperCharge.
- Platform: Snapdragon 8 Gen 3; MagicOS 8.0 based on Android 14 ([Honor buying guide](https://www.honor.com/ae-en/shop/buying-guide/introducing-honor-magic6-pro/), [Mighty Gadget review](https://mightygadget.com/honor-magic6-pro-review/)).
- Cell count: **unverified**. Only a battery-factory page claims "single-cell dual-interface" (model HB566880EHW) ([longhehui](https://www.longhehui.com/ru/h-nd-253.html)); no major teardown found.
- Charger protocol: 80 W needs Honor's proprietary SuperCharge; GSMArena tested with several adapters ([review, lab tests](https://www.gsmarena.com/honor_magic6_pro-review-2674p3.php)). Whether `EXTRA_PLUGGED`, `max_charging_*` or any public field distinguishes SuperCharge from PD: unknown.

### On-device checks to run on a Magic6 Pro (by the user, not done here)

Read-only shell commands; none change device state:

1. `dumpsys battery` while unplugged, on USB-PD charger, on SuperCharge, on wireless: note extra OEM fields, `Max charging current/voltage`.
2. `cmd battery get current_now` (may print nothing if the flag is off).
3. `ls /sys/class/power_supply/` and `cat .../battery/{current_now,voltage_now,charge_full,charge_full_design,cycle_count}` as shell.
4. From a test app: `CURRENT_NOW` sign/magnitude vs status, value change interval, `ENERGY_COUNTER`, `EXTRA_CYCLE_COUNT`, `EXTRA_CHARGING_STATUS`.
5. Compare `I × V` at 80 W charging against charger-reported power to detect dual-cell halving.
