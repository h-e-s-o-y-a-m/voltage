# User pain points

Snapshot date: 2026-12-18. Audience: the VOLTAGE team prioritizing features.

**How the ranking was made:** 2,971 Google Play reviews (1★–3★, up to 150 "most relevant" per star level) of 8 apps were tagged by keyword: Ampere, AccuBattery, Battery Guru, Electron, DevCheck, 3C Battery Manager, BatteryBot, BatteryBot Pro. "Mentions" is the number of reviews matching the keywords. It is an upper bound (one review can match several themes, and a match is not always a complaint). "Apps" is how many of the 8 apps had at least one match. Reddit and XDA could not be read (see [market-research.md](market-research.md)). Review citations give the app listing, star rating and date; review texts are paraphrased.

Listings: [Ampere](https://play.google.com/store/apps/details?id=com.gombosdev.ampere&hl=en) · [AccuBattery](https://play.google.com/store/apps/details?id=com.digibites.accubattery&hl=en) · [Battery Guru](https://play.google.com/store/apps/details?id=com.paget96.batteryguru&hl=en) · [Electron](https://play.google.com/store/apps/details?id=com.mahersafadi.electron&hl=en) · [DevCheck](https://play.google.com/store/apps/details?id=flar2.devcheck&hl=en) · [3C Battery Manager](https://play.google.com/store/apps/details?id=ccc71.bmw&hl=en) · [BatteryBot](https://play.google.com/store/apps/details?id=com.darshancomputing.BatteryIndicator&hl=en) · [BatteryBot Pro](https://play.google.com/store/apps/details?id=com.darshancomputing.BatteryIndicatorPro&hl=en)

## Ranked pain points

### 1. Intrusive ads and aggressive monetization: 332 ad mentions, 94 subscription/paywall mentions; 8 apps
- Electron: full-screen video ads with sound interrupting use (1★ 2022-08-31); ads on every tab switch (1★ 2026-11-25).
- 3C: consent screen that only goes away after accepting all ads (1★ 2023-07-11); unskippable full-screen ads (1★ 2025-02-19).
- Battery Guru: users want a one-time purchase instead of a subscription (1★ 2022-05-29, 2★ 2026-11-28). AccuBattery: late-loading full-screen ads cause accidental taps (1★ 2026-10-22).

**VOLTAGE response:** no ads, no IAP, no subscription. Every feature is free, including history and export.

### 2. Health and capacity estimates not trusted: 304 mentions, 8 apps; plus 47 "no full charge detected", 6 apps
- AccuBattery: health 105–110% on a new phone, then 92% years later (1★ 2025-03-25). Pixel 11 never registers a full charge, so health is never shown (1★ 2026-12-16).
- Battery Guru: estimate above 85% after about 30 sessions while Android reports 75% (1★ 2026-12-05). 3C: capacity 22.8% low on a 5-month-old Honor Magic 8 Pro (1★ 2026-11-07).
- Samsung Community: estimates unreliable with few or short sessions ([thread](https://r2.community.samsung.com/t5/Galaxy-A/Accu-battery/td-p/5646186), [thread](https://r1.community.samsung.com/t5/galaxy-a/is-accubattery-accurate/td-p/17834297)).

**VOLTAGE response:**
- Show OEM-provided data first: cycle count on API 34+ and state of health via optional Shizuku/ADB ([BatteryManager reference](https://developer.android.com/reference/android/os/BatteryManager)).
- Label estimates with the number of sessions and a confidence level, and show "not enough data" instead of a number when data is thin.
- Never require a 0→100% charge.

### 3. Wrong current or power values: 184 mentions, 8 apps
- Ampere: app shows 700 mA charging while a USB tester shows 0 mA (1★ 2022-11-09); a 5 W and a 24 W charger give the same reading (1★ 2023-08-21).
- 3C: readings far from an inline USB power meter (1★ 2026-02-27); value doubled until the unit was set to µA (1★ 2026-01-11).
- OEM unit deviations: Samsung reports mA instead of µA ([Samsung developer forum](https://forum.developer.samsung.com/t/charging-current-battery-property-current-now/13517), [BattWatch #440](https://github.com/almothafar/BattWatch/issues/440)).

**VOLTAGE response:**
- µA/mA auto-detection with a manual override.
- Sanity checks: compare integrated current with the change in `CHARGE_COUNTER`, and flag implausible values.
- A raw-value view, and a plain note that phone readings are approximate.

### 4. Monitoring stops in the background, leaving gaps in history: 142 mentions, 8 apps
- AccuBattery: history and alarm stop after about 41 min on a Pixel 6 Pro (1★ 2022-03-10); killed by HyperOS on a Xiaomi 14 Ultra despite exemptions (1★ 2024-06-25).
- AccuBattery: One UI 3.1 puts the app to sleep (1★ 2021-04-24). DevCheck developer points users to [dontkillmyapp.com](https://dontkillmyapp.com) (reply 2026-12-12).

**VOLTAGE response:**
- Record gaps explicitly and show a "monitoring was interrupted" banner.
- One-screen OEM-specific setup guidance.
- Rely on system broadcasts and low-frequency sampling to reduce kill risk. That this reduces kills is a hypothesis to test on devices.

### 5. Watts shown don't match the charger, and fast charging isn't recognized: 117 mentions, 8 apps
- Ampere: mA with no voltage misleads on 9 V/12 V chargers (1★ 2019-12-07); 25 W "super fast" charging shows about 5 W (1★ 2020-09-09).
- AccuBattery: 120 W charger shows 20–30 W (1★ 2026-09-19). DevCheck: calibration calls a 109 W charger too slow (1★ 2026-11-21).
- Electron only recognizes up to "fast charging" (user comment on [AppBrain](https://www.appbrain.com/app/electron-battery-health-info/com.mahersafadi.electron)).

**VOLTAGE response:**
- Always show W, V and mA together.
- Label the value "power into battery" and explain in one line why it is lower than the charger rating (phone load, taper, heat). Battery Guru's listing gives the same explanation.
- Do not invent "charging type" labels from wattage thresholds.

### 6. Alarms unreliable: 113 mentions, 7 apps
- AccuBattery: full-charge alarm fires at 99%, not 100% (1★ 2026-10-04); the app closes, so the alarm never fires (1★ 2023-07-01).
- Battery Guru: full-charge reminder keeps firing after the charge completes (1★ 2026-02-20). BatteryBot Pro: alarm is a silent notification (1★ 2019-12-11).

**VOLTAGE response:** this is out of the core scope unless alarms are added. If they are added: an exact threshold, a single firing per session, and a choice of sound or silent.

### 7. Updates remove features or force reconfiguration: 108 mentions, 8 apps
- DevCheck: battery health % and estimated capacity removed (1★ 2026-12-11, 2025-09-11).
- Electron: redesign forced users to pick charging or discharging manually, then was rolled back (3★ 2026-10-29, developer reply 2026-11-04).
- Battery Guru: users say an older version was the last that worked well (1★ 2026-07-09), and frequent updates require reopening the app (1★ 2024-07-14).

**VOLTAGE response:** stable core screens; settings survive updates; monitoring resumes after an update without user action.

### 8. No reading at all: 0 mA, "Unknown", stuck or capped values: 107 mentions, 8 apps
- Ampere: always ±1000 mA on a Redmi 4A (1★ 2020-06-30); capped at about 5000 mA on a Note 10+ (1★ 2020-02-07); shows an integer limit on a Poco M4 Pro (2★ 2023-01-25).
- 3C: always -2 mA on a Poco X5 (2★ 2023-04-10). AccuBattery: values sit at 0 on an Honor Magic 5 Pro (2★ 2023-07-20).

**VOLTAGE response:** detect `Integer.MIN_VALUE`, 0 and constant values, and show "not reported by this device" instead of a number. Per-device notes could be collected locally and exported by the user, with no telemetry.

### 9. The monitor itself drains the battery: 99 mentions, 7 apps
- Electron: drain hidden from Android battery stats on a Pixel 7 for a long time (1★ 2023-08-31, 69 helpful votes).
- BatteryBot: standby drain doubled after install (1★ 2019-02-20). Battery Guru: background connection and heat (1★ 2026-02-25).

**VOLTAGE response:**
- No network and no ad SDKs.
- Adaptive sampling: frequent only while the live screen is open or the phone is charging.
- Show VOLTAGE's own measured overhead in the app.

### 10. Wrong time-to-full or time-remaining estimates: 62 mentions, 8 apps
- BatteryBot: same time-to-full with a Warp charger as with a standard one (1★ 2022-08-08); estimate does not match the phone's own (1★ 2021-08-04).
- BatteryBot Pro: time-to-full should respect Samsung's 80% limit (review 2026-09-14); two screens show different values (1★ 2021-12-08).

**VOLTAGE response:**
- Time-to-target that accounts for the charge-rate taper and a user-set or detected cap.
- Compare with `computeChargeTimeRemaining()` (API 28+) where it is available.
- Show a range rather than a single precise value.

### 11. Paid features lost offline or after reinstall: 33 mentions, 7 apps
- Ampere: Pro features disappear without internet (1★ 2021-05-06, 154 helpful votes); paid licence suddenly requires payment again (1★ 2026-12-07).
- Electron: restored lifetime purchase not honoured after the switch to a subscription (1★ 2026-06-19).

**VOLTAGE response:** no purchases and no licence checks, so the app is fully functional offline.

### 12. Sign of current confusing (negative while charging, or the reverse): 23 mentions, 6 apps
- Ampere: says "charging" while the level drops (1★ 2019-07-09). 3C: negative mAh while fast charging on a Redmi 3S Prime (1★ 2016-09-07).
- The platform defines positive as into the battery, but OEMs flip the sign ([Android reference](https://developer.android.com/reference/android/os/BatteryManager), [AOSP Health 2.1](https://source.android.com/docs/core/perf/health/implementation-2-1)). Beam offers an inverted-current toggle ([F-Droid](https://f-droid.org/packages/montafra.beam/)).

**VOLTAGE response:**
- Normalize the sign by plug and status state, but keep a genuine net discharge while plugged in. Show it as "plugged in, battery still discharging".
- Manual invert override.

### 13. Persistent or non-dismissible notification: 21 mentions, 6 apps
- Ampere: non-dismissible "Measurement is running" notification (1★ 2022-11-18).
- Electron: icon stays visible on One UI after disabling it (2026-10-22). BatteryBot Pro: repeated prompts to re-enable a disabled notification (1★ 2020-12-13).

**VOLTAGE response:** no foreground notification for live viewing. If background history needs one, it is opt-in, at minimum priority, and the app explains why.

## Low-frequency themes (fewer than 10 keyword matches, or seen only anecdotally)
- **Poor or short charts, no long-term averages:** Ampere user left for AccuBattery to get averages over time (3★ 2019-01-31). Battery Guru graph changes made per-session usage harder to read (1★ 2026-07-09).
- **Complex setup:** AccuBattery is hard to set up just for an 80% alarm (1★ 2026-11-22). 3C is called "weirdly complicated" (1★ 2020-06-10).
- **Advice that contradicts OEM charge limits:** AccuBattery needs 100% charges for health while recommending 80% (1★ 2023-01-09, 2026-08-06).

**VOLTAGE response:** one live screen with W/V/mA and a scrollable session history with min/avg/max per session. No charging "advice" that conflicts with OEM battery-protection modes.
