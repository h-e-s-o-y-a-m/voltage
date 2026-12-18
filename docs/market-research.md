# Market research: Android battery and charging monitors

Snapshot date: 2026-12-18. Audience: the VOLTAGE team deciding scope and positioning.

Per-app details are in [competitor-analysis.md](competitor-analysis.md); ranked user complaints are in [user-pain-points.md](user-pain-points.md).

## Scope and method

**Apps covered (Google Play):** Ampere, AccuBattery, Battery Guru, Electron, DevCheck, 3C Battery Manager (chosen as the "Battery Monitor" representative because it has the most Play reviews among apps that market themselves as a battery monitor), BatteryBot / BatteryBot Pro, Battery Monitor (Tomasz Świstak).
**Apps covered (F-Droid / GitHub only):** Wattz, Beam, Plus Plus Battery, Battery Charge Limit, Charge Meter.

**Sources:**
- Google Play listing pages (en-US), fetched 2026-12-18: header data (rating, review count, install bucket, "Contains ads" / "In-app purchases" labels), description, Data safety summary, "Updated on" date.
- Google Play reviews: up to 150 "most relevant" reviews per star level (1, 2 and 3 stars) for each of the 8 Play apps, 2,971 reviews in total. They were fetched from the Play web client and tagged by keyword. The counts are an upper bound: a keyword match does not prove the review is about that problem. They show which problems are frequent, not exact shares.
- F-Droid package pages, GitHub READMEs, Android developer reference, AOSP docs.
- Samsung Community forums and Samsung developer forum.

**Not available:** Reddit returned no usable results through web search, and direct access was blocked, so Reddit is **not** a source here. XDA thread pages returned HTTP 403 and were not read directly. AccuBattery's methodology page returned HTTP 403.

## Market overview

### Confirmed (source)

**Categories of apps**

| Category | Examples | What they do |
|---|---|---|
| Live current/charger testers | Ampere, Charge Meter, Wattz, Beam | Show instantaneous mA (some also V, W) to compare chargers and cables |
| Health/capacity estimators | AccuBattery, Battery Guru, Electron, 3C Battery Manager | Log charge sessions and estimate full capacity (mAh) and wear |
| Status-bar indicators / loggers | BatteryBot, Battery Monitor (Świstak) | Percent icon, notification, alarms, logs, CSV export |
| System-info suites | DevCheck | Battery tab inside a hardware-info app; battery history is in the paid tier |
| Charge limiters (root) | Battery Charge Limit, Battery Charge Limiter (fork) | Stop charging at a set level via kernel control files |

Sources: [Ampere](https://play.google.com/store/apps/details?id=com.gombosdev.ampere&hl=en), [AccuBattery](https://play.google.com/store/apps/details?id=com.digibites.accubattery&hl=en), [Battery Guru](https://play.google.com/store/apps/details?id=com.paget96.batteryguru&hl=en), [DevCheck](https://play.google.com/store/apps/details?id=flar2.devcheck&hl=en), [Battery Charge Limit (GitHub)](https://github.com/sriharshaarangi/BatteryChargeLimit), [Wattz](https://f-droid.org/packages/dubrowgn.wattz/).

**Monetization patterns on Play**
- Ads plus in-app purchases is the norm: Ampere, AccuBattery, Battery Guru, Electron and 3C Battery Manager all show "Contains ads" and "In-app purchases" on Play (listings linked above, [Electron](https://play.google.com/store/apps/details?id=com.mahersafadi.electron&hl=en), [3C](https://play.google.com/store/apps/details?id=ccc71.bmw&hl=en)).
- Battery Guru sells a subscription and also unlocks Premium for 24 or 48 hours if you watch ads ([listing](https://play.google.com/store/apps/details?id=com.paget96.batteryguru&hl=en)).
- AccuBattery Pro gates history older than 1 day, themes, detailed notification and ad removal ([listing](https://play.google.com/store/apps/details?id=com.digibites.accubattery&hl=en)).
- Ad-free paid-upfront apps exist: BatteryBot Pro ($2.99) and Battery Monitor by Świstak ($5.49 on Play). DevCheck is ad-free, with a Pro upgrade ([BatteryBot Pro](https://play.google.com/store/apps/details?id=com.darshancomputing.BatteryIndicatorPro&hl=en), [Battery Monitor](https://play.google.com/store/apps/details?id=codes.swistak.batterymonitor&hl=en), [DevCheck](https://play.google.com/store/apps/details?id=flar2.devcheck&hl=en)).
- Electron's developer moved from a lifetime purchase to a subscription. Reviews report that restored lifetime purchases stopped working, and the developer acknowledged in a Nov 2026 reply that the ad load was bad ([listing](https://play.google.com/store/apps/details?id=com.mahersafadi.electron&hl=en), 1★ reviews 2026-06-19 and 2026-11-25).

**Privacy declarations (Play Data safety)**
- AccuBattery: may share Location, App activity, Device IDs with third parties; may collect Location, Personal info and others.
- Ampere: may share Location, App activity and 2 other data types.
- Electron: may share Location, App info and performance, Device IDs.
- Battery Guru: may share and collect App activity, App info and performance, Device IDs.
- BatteryBot / BatteryBot Pro / Battery Monitor (Świstak): no data shared, no data collected.

Sources: the Play listings linked above.

**Distribution channels**
- Play holds the large install bases: Ampere and AccuBattery 10M+ each, DevCheck 10M+, BatteryBot 5M+, Battery Guru, Electron and 3C 1M+ each (Play install buckets, 2026-12-18).
- F-Droid hosts small, MIT/GPL, ad-free monitors: Wattz (MIT, v1.20, Aug 2025), Beam (MIT fork of Wattz, v2.6, Dec 16 2026), Plus Plus Battery (MIT, OnePlus/Oppo/Realme focus, v2.3.7, Nov 2025), BatteryBot Pro (GPL-3.0, Oct 2026 build). Battery Charge Limit (GPL-3.0, root) has had no release since 2018. Sources: [Wattz](https://f-droid.org/packages/dubrowgn.wattz/), [Beam](https://f-droid.org/packages/montafra.beam/), [Plus Plus Battery](https://f-droid.org/en/packages/com.dijia1124.plusplusbattery/), [BatteryBot Pro F-Droid](https://f-droid.org/packages/com.darshancomputing.BatteryIndicatorPro/), [Battery Charge Limit search summary / IzzyOnDroid archive](https://apt.izzysoft.de/fdroid/index/apk/com.slash.batterychargelimit?repo=archive).
- Battery Monitor (Świstak), a GPL-3.0 fork of BatteryBot Pro, is distributed on GitHub, F-Droid and Play ([GitHub](https://github.com/tswistak/Battery-Monitor)).

**Platform facts that limit every app**
- `BATTERY_PROPERTY_CURRENT_NOW` is documented as microamperes, positive = into the battery. `CURRENT_AVERAGE` has a hardware-dependent averaging window. Unsupported properties return `Integer.MIN_VALUE` ([Android reference](https://developer.android.com/reference/android/os/BatteryManager)).
- AOSP Health HAL requires the correct sign and µA ([AOSP Health 2.1](https://source.android.com/docs/core/perf/health/implementation-2-1)), but OEMs deviate. Examples: Samsung Z Fold 3 reports mA instead of µA ([Samsung developer forum](https://forum.developer.samsung.com/t/charging-current-battery-property-current-now/13517)); Galaxy S23+ reports mA ([BattWatch issue #440](https://github.com/almothafar/BattWatch/issues/440)); some older Samsung models report only the charger's maximum current, not a measured value ([Ampere listing](https://play.google.com/store/apps/details?id=com.gombosdev.ampere&hl=en)).
- `EXTRA_CYCLE_COUNT` is public since API 34. `EXTRA_CAPACITY_LEVEL` was added in API 36. State-of-health is not in the public `BatteryManager` reference ([Android reference](https://developer.android.com/reference/android/os/BatteryManager)). Reading it requires `BATTERY_STATS`, granted via ADB or Shizuku ([summary of AOSP source and app practice](https://androxus.com/blogs/does-your-phone-have-a-bms)). Cycle count is filled only when the OEM HAL provides it (same source).
- Apps report current at the battery, not charger output. Battery Guru and Ampere both say so in their listings: battery current excludes what the phone itself consumes, so it reads lower than the charger's rating.
- OEM background killing (Samsung, Xiaomi/HyperOS, Huawei/Honor and others) stops logging even with exemptions granted. The DevCheck developer points users to [dontkillmyapp.com](https://dontkillmyapp.com) in a Dec 2026 reply ([DevCheck listing](https://play.google.com/store/apps/details?id=flar2.devcheck&hl=en)).

### Hypothesis

- Users who search for a "battery app" want two different things: "how fast is my charger" (live W) and "how worn is my battery" (health). Most apps optimize for one and confuse the other.
- No current Play app combines all of: free, no ads, offline, no telemetry, full history, export. That position is held only by small F-Droid apps that lack history (Wattz, Beam) or by paid apps (Battery Monitor by Świstak, BatteryBot Pro).
- Trust in health estimates is falling as Android exposes OEM health and cycle data and users compare the two. A 2026-12-05 Battery Guru review shows this: after about 30 sessions the app estimated above 85%, while Android itself reported 75%.

## Key findings

### Confirmed (source)

1. **Ads and monetization are the most frequent complaint.** "ads" keywords matched 332 of 2,971 negative or mixed reviews, across all 8 Play apps. The highest counts were Battery Guru (88), Electron (76), 3C (60) and Ampere (53). Specific complaints:
   - Electron: full-screen video ads with sound ([listing](https://play.google.com/store/apps/details?id=com.mahersafadi.electron&hl=en)).
   - 3C: a consent screen that only goes away after accepting all ads ([listing](https://play.google.com/store/apps/details?id=ccc71.bmw&hl=en)).
   - AccuBattery: full-screen ads that load late and cause accidental taps, and in 2026 an ad claiming the phone had been hacked ([listing](https://play.google.com/store/apps/details?id=com.digibites.accubattery&hl=en), reviews 2026-10-22 and 2026-08-05).
2. **Health/capacity estimates are distrusted.** AccuBattery had 148 health/capacity keyword matches and 29 "no full charge detected" complaints, including Pixel 11 reports in Dec 2026; its last Play update was Nov 6, 2025. Samsung Community threads describe the estimate as unreliable with few or short sessions ([1](https://r2.community.samsung.com/t5/Galaxy-A/Accu-battery/td-p/5646186), [2](https://eu.community.samsung.com:443/t5/other-galaxy-s-series/new-s10-battery-health-88/td-p/3739738), [3](https://r1.community.samsung.com/t5/galaxy-a/is-accubattery-accurate/td-p/17834297)).
3. **Users expect charger watts and get battery current.** Ampere has 58 watt/fast-charge matches. Users with 25–120 W chargers see 5–30 W, or mA without voltage, and call the app "inaccurate" ([Ampere listing](https://play.google.com/store/apps/details?id=com.gombosdev.ampere&hl=en), reviews 2020-09-09, 2024-02-07, 2019-12-07; [AccuBattery](https://play.google.com/store/apps/details?id=com.digibites.accubattery&hl=en), review 2026-09-19).
4. **Values that are stuck, zero, capped or scaled wrongly are reported for every app.** Examples:
   - Ampere showed a fixed 1000 mA on a Redmi 4A.
   - Ampere was capped at about 5000 mA on a Note 10+.
   - 3C showed double current until the user switched the unit to µA.
   - 3C showed -2 mA on a Poco X5.

   Sources: [Ampere](https://play.google.com/store/apps/details?id=com.gombosdev.ampere&hl=en), [3C](https://play.google.com/store/apps/details?id=ccc71.bmw&hl=en), reviews 2020-06-30, 2020-02-07, 2026-01-11, 2023-04-10.
5. **Logging breaks when the OS kills the app.** There were 142 matches across all 8 apps. Reported cases: Samsung One UI 3.1 (AccuBattery), Pixel 6 Pro on Android 12 (AccuBattery alarm and history stopped), Xiaomi HyperOS (AccuBattery), and Battery Guru not logging for days.
6. **Paid features tied to online licence checks fail.** A Pro user of Ampere reported Pro features disappearing while offline (154 "helpful" votes). Other reports: purchases lost or not restored (Ampere 2026-11-12, Electron 2026-06-19), and a paid widget reverting to a paywall (Ampere 2026-12-07).
7. **Open-source apps already handle unit and sign quirks with toggles or heuristics.**
   - Beam: µA/mA scalar setting and an inverted-current toggle ([F-Droid](https://f-droid.org/packages/montafra.beam/)).
   - Charge Meter: guesses µA when the magnitude is at least 20,000, flips the sign by plug state, and shows the raw value ([GitHub](https://github.com/Squidly1408/charge-meter)).
   - 3C: manual mA/µA setting (review 2026-01-11).

### Hypothesis

- A "data quality" layer (unit detection, sign normalization, a confidence label per value, and showing raw values) would cut the largest category of "wrong values" complaints. Battery Guru has started labelling readings as Verified / Estimated / Approximate / Learning ([listing](https://play.google.com/store/apps/details?id=com.paget96.batteryguru&hl=en)), which suggests competitors see the same need.
- Users accept that phone readings are approximate if the app says so plainly. Ampere's 4.5★ rating despite "not mA accurate" in its description supports this weakly.

## Gaps and opportunities

| Gap (confirmed in sources above) | Opportunity for VOLTAGE |
|---|---|
| No mainstream Play app is free, ad-free, offline and telemetry-free with history and export | That combination is the product's position; only F-Droid apps come close, and they lack history (Wattz, Beam) or are paid (Battery Monitor, BatteryBot Pro) |
| mA-only readouts, no voltage, no watts | Show W = V × I at the battery, always with units, and a one-line note that this is battery-side power, not the charger rating |
| Unit and sign chaos across OEMs | Automatic µA/mA detection with a manual override, sign normalization, and a "raw value" debug view |
| Health estimate presented as fact | Show the OEM-reported health or cycle count when available (API 34+ cycle count; SoH via Shizuku/ADB). Label every estimate with its sample size and confidence, and never ask the user to charge to 100% |
| Logging silently stops | Detect gaps in the history and say so in the UI, with OEM-specific guidance (dontkillmyapp) |
| Paid features vanish offline or on reinstall | No licence checks: everything works offline by design |
| Time-to-full ignores OEM charge limits (80%, adaptive) | Estimate to the real cap when it is detectable; otherwise let the user set the target. Requested in a [BatteryBot Pro review](https://play.google.com/store/apps/details?id=com.darshancomputing.BatteryIndicatorPro&hl=en), 2026-09-14 |

Whether each opportunity is technically achievable on specific OEMs is **not verified** and needs device testing.
