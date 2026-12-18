# Competitor analysis

Snapshot date: 2026-12-18. Audience: the VOLTAGE team choosing features and positioning.

Method and market context: [market-research.md](market-research.md). Complaint ranking: [user-pain-points.md](user-pain-points.md).

Ratings, review counts and install buckets come from the Google Play listing header (en-US) on 2026-12-18. "Reviews: …" lines are paraphrased Google Play reviews from the linked listing, cited by star rating and date. "?" means not verified.

## Profiles

### Ampere
- **Listing:** [Google Play](https://play.google.com/store/apps/details?id=com.gombosdev.ampere&hl=en). Developer Brain_trapp (Márton Árpád Gombos, Germany). 4.5★, 334K reviews, 10M+ installs, updated Dec 13, 2026.
- **Model:** free, with ads and in-app purchases. Pro adds widgets, notification, alerts and Wear OS alerts. Pro price is **not verified**.
- **Features:** live charge/discharge current. v4.37.10 release notes add 2x1 widgets and max USB current/voltage/power.
- **Measurement (per listing):**
  - Shows a value only after about 10 s of "measuring".
  - The value is the average of 50 samples with the top and bottom 10 dropped.
  - Discharge is shown as negative.
  - Has an "old measurement method" fallback for devices that show 0 mA.
  - The listing says the app is not meant to be mA accurate and is only for comparing chargers and cables on the same device.
- **Limits (per listing):** some Samsung firmware reports only the charger's maximum current, not a measured value. The listing names a list of unsupported models.
- **Reviews:**
  - Shows mA with no voltage or watts, so users with fast chargers think it is wrong (2019-12-07, 2020-09-09, 2024-02-07).
  - Capped at about 5000 mA on a Note 10+ (2020-02-07).
  - Fixed 1000 mA on a Redmi 4A (2020-06-30).
  - Pro features lost while offline (2021-05-06, 154 helpful votes).
  - Persistent non-dismissible "Measurement is running" notification (2022-11-18).
  - Paid licence lost (2026-11-12, 2026-12-07).

### AccuBattery
- **Listing:** [Google Play](https://play.google.com/store/apps/details?id=com.digibites.accubattery&hl=en). Developer Digibites Technology B.V. (Rotterdam). 4.7★, 614K reviews, 10M+ installs, **last updated Nov 6, 2025**.
- **Model:** ads and in-app purchases. Pro adds no ads, history older than 1 day, dark/AMOLED themes and a detailed notification. Price is **not verified**.
- **Features:**
  - Capacity in mAh measured from charge sessions.
  - Wear per session.
  - Per-app usage (foreground app attribution).
  - Deep-sleep share.
  - Charge alarm (default 80%).
  - Remaining charge and use time.
  - Ongoing notification.
- **Measurement:** reads the charge controller and integrates current over sessions. The current Play release notes say some sessions are excluded from the health calculation and that sessions with charging paused (e.g. Sony's 80% limit) are handled.
- **Reviews:**
  - Health estimate disputed: 105–110% on a new phone, later 92%; 94% after 3 months on an unchanged battery (2025-03-25, 2026-12-09).
  - "No full charges detected" on Pixel 10/11 and others (2026-12-15, 2026-12-16, 2025-03-26 with 273 helpful votes).
  - Alarm fires at 99% (2026-10-04).
  - Killed in the background on Samsung One UI, Pixel and HyperOS.
  - Full-screen ads, including one claiming the phone was hacked (2026-08-05).
- **Community view:** Samsung Community threads say the estimate needs weeks of sessions and is unreliable with short charges ([thread](https://r2.community.samsung.com/t5/Galaxy-A/Accu-battery/td-p/5646186), [thread](https://r1.community.samsung.com/t5/galaxy-a/is-accubattery-accurate/td-p/17834297), [S10 at 88% on day one](https://eu.community.samsung.com:443/t5/other-galaxy-s-series/new-s10-battery-health-88/td-p/3739738)).

### Battery Guru
- **Listing:** [Google Play](https://play.google.com/store/apps/details?id=com.paget96.batteryguru&hl=en). Developer Paget96 (Danijel Markov, Serbia). 4.5★, 36K reviews, 1M+ installs, updated Dec 17, 2026.
- **Model:** ads plus a Premium subscription. In a Dec 2026 reply the developer lists weekly, monthly and yearly plans. Premium can also be unlocked for 24 or 48 h by watching ads. Premium adds overlays, history beyond 30 days, monthly summaries and more charging-screen styles. Prices are **not verified**.
- **Features (most complete feature list found):**
  - Live mA, W and mV, with a time-to-full estimate.
  - Charge score.
  - Health in mAh and %, with a confidence label per reading (Verified / Estimated / Approximate / Learning). Uses the phone's own health figure when available.
  - Cycle count from the system, or calculated from sessions.
  - Dual-cell setting.
  - Session history.
  - CSV and PDF export, encrypted backup.
  - 11 widgets.
  - Charging/always-on screen.
  - Optional anonymous comparison with the same phone model.
- **Measurement:** listing says power is measured going into the battery and so reads below the charger rating.
- **Reviews:**
  - Intrusive ads; the developer replied that ads are not intrusive (2021-11-23).
  - Users object to a subscription and want a one-time purchase (multiple; 2026-11-28).
  - Health is high while Android reports 75% (2026-12-05).
  - Wrong capacity after manual input (2026-10-28).
  - Frequent updates require reopening or reconfiguring the app (2024-07-14, 2026-08-19).
  - Did not log for days (per Play review summarized in search results; exact date **not verified**).

### Electron: battery health info
- **Listing:** [Google Play](https://play.google.com/store/apps/details?id=com.mahersafadi.electron&hl=en). Developer Maher Safadi. 3.8★, 10K reviews, 1M+ installs, updated Nov 4, 2026.
- **Model:** ads and in-app purchases. Users report a switch from a lifetime purchase to a subscription (2026-06-19).
- **Features (listing):** health/wear, current mAh level, charging type, temperature, current and average current, voltage. Per [APKPure](https://apkpure.com/electron-battery-health-info/com.mahersafadi.electron/amp), v3.1.x added charging history with 7-day charts, widgets and an always-on charging screen. The developer said in a Nov 4, 2026 reply that he rolled back the new version, so the current feature set is **not verified**.
- **Reviews:**
  - Full-screen video ads with sound (2022-08-31, 2022-04-15).
  - Ads on every tab switch (2026-11-25).
  - Restored purchase not honoured (2026-06-19).
  - "Capacity" appears to be design capacity × percent (2022-06-11).
  - Self-drain hidden from battery stats on a Pixel 7 (2023-08-31, 69 helpful votes).
  - Notification icon can't be hidden on One UI (2026-10-22).
  - A user comment on [AppBrain](https://www.appbrain.com/app/electron-battery-health-info/com.mahersafadi.electron) says the app only recognises up to "fast charging".

### DevCheck (flar2)
- **Listing:** [Google Play](https://play.google.com/store/apps/details?id=flar2.devcheck&hl=en). 4.7★, 36.2K reviews, 10M+ installs, updated Dec 11, 2026.
- **Model:** in-app purchase (Pro); the listing states it is ad-free. Pro price is **not verified**.
- **Battery features:** status, temperature, level, health, voltage, current, power, capacity. Pro adds Battery Monitor (screen-on/off statistics; "Battery Monitor 2" in v6.73), widgets and floating monitors. Root and Shizuku are supported for more data.
- **Reviews:**
  - Battery health % and estimated capacity removed or hidden after updates (2025-09-11, 2026-12-11, 2026-12-15).
  - Calibration claims a 109 W Oppo charger is too slow (2026-11-21).
  - Floating monitors killed by the OEM (2026-12-12).
  - No "since unplug" view (2026-01-12).

### 3C Battery Manager (Battery Monitor representative)
- **Listing:** [Google Play](https://play.google.com/store/apps/details?id=ccc71.bmw&hl=en). Developer 3c. 4.0★, 21.5K reviews, 1M+ installs, updated Dec 15, 2026.
- **Model:** ads and in-app purchases. IAP removes ads and unlocks graph widgets, unlimited alarms and more.
- **Features:**
  - History of %, mA, mW, mV and temperature, with zoomable graphs.
  - Run-time estimates.
  - Calculated capacity and aging.
  - Multiple batteries.
  - Experimental root charge limit.
  - Widgets.
  - Manual mA/µA unit setting (per a 2026-01-11 review).
- **Reviews:**
  - Full-screen unskippable ads (2025-02-19).
  - Consent screen that only clears with "accept all" (2023–2024).
  - Doubled current until the unit was changed (2026-01-11).
  - Capacity 22.8% low on a 5-month-old Honor Magic 8 Pro while the system reports 100% (2026-11-07).
  - Capacity of 1 mAh on a Galaxy A71 (2021-02-07).

### BatteryBot / BatteryBot Pro
- **Listings:** [BatteryBot](https://play.google.com/store/apps/details?id=com.darshancomputing.BatteryIndicator&hl=en) (4.2★, 57K reviews, 5M+, last updated Dec 2, 2021) and [BatteryBot Pro](https://play.google.com/store/apps/details?id=com.darshancomputing.BatteryIndicatorPro&hl=en) (4.3★, 6.45K reviews, 100K+, $2.99, updated Sep 14, 2026). Developer Darshan Computing, LLC. [F-Droid](https://f-droid.org/packages/com.darshancomputing.BatteryIndicatorPro/), GPL-3.0.
- **Model:** no ads. The free app is basic; Pro is a one-time purchase with lifetime updates.
- **Features:**
  - Percent icon in the status bar.
  - Time-remaining estimate.
  - Temperature, health, voltage.
  - Pro: alarms, mA current "on supported devices", logs with CSV export, 4x1 widget.
- **Reviews:**
  - Time-to-full ignores OEM charge limits such as Samsung's 80% (2026-09-14).
  - Two screens show different time-remaining values (2021-12-08).
  - Repeated prompts to re-enable a disabled notification (2020-12-13).
  - Pro update fails to install on a Galaxy A55 with Android 16 (2026-10-17).

### Battery Monitor (Tomasz Świstak)
- **Sources:** [Google Play](https://play.google.com/store/apps/details?id=codes.swistak.batterymonitor&hl=en) ($5.49, 10+ installs, updated Dec 11, 2026), [GitHub](https://github.com/tswistak/Battery-Monitor) (GPL-3.0-or-later, also on F-Droid per README). A rebranded continuation of BatteryBot Pro.
- **Features:**
  - Live readings; battery-side power calculated from V × I.
  - Interactive history charts.
  - Alarms.
  - Persistent notification, with Live Updates on Android 16+.
  - Widgets.
  - CSV/JSON export, including automatic export.
  - Backup and restore.
  - Optional root, Shizuku or ADB-granted readings.
  - Play Data safety: no data collected or shared.
- **Reviews:** none on Play yet.

### Open-source and F-Droid apps
- **[Wattz](https://f-droid.org/packages/dubrowgn.wattz/):** Dustin Brown, MIT, v1.20 (Aug 2025), Android 9+.
  - Status-bar W/A/V/Wh/Ah/°C and time to full.
  - No ads or data collection (per listing).
  - History is not listed.
- **[Beam](https://f-droid.org/packages/montafra.beam/):** montafra, MIT, fork of Wattz, v2.6 (Dec 16, 2026).
  - Status-bar metric.
  - µA→mA scalar correction and an inverted-current toggle.
  - Adjustable polling, widget.
- **[Plus Plus Battery](https://f-droid.org/en/packages/com.dijia1124.plusplusbattery/):** MIT, Android 12+, aimed at OnePlus/Oppo/Realme.
  - Live V/I/W.
  - Cycle-count history.
  - Full-charge capacity estimated without root at 100% and 0 mA; FCC and state of health read via root.
- **[Charge Meter](https://github.com/Squidly1408/charge-meter):** MIT Flutter app, GitHub only with no releases.
  - Live mA/V/W.
  - Timed cable tests with a leaderboard.
  - Unit heuristic (µA when the magnitude is at least 20,000) and sign normalization by plug state; the raw value is shown.
- **[Battery Charge Limit](https://github.com/sriharshaarangi/BatteryChargeLimit):** GPL-3.0, root only; last F-Droid release v1.1.1 in 2018. Maintained fork: [Battery Charge Limiter](https://apt.izzysoft.de/fdroid/index/apk/io.github.muntashirakon.bcl) (root, v1.1.0, July 2024).

## Comparison table

| App | Price / model | Ads | Live W | Current sign/unit handling | History | Capacity estimate | Health | Widgets | Export | Open source | License |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Ampere | Free + IAP | Yes | ? (max USB power in latest notes) | Negative on discharge; "old method" fallback | ? | ? | ? | Pro | ? | No | Proprietary |
| AccuBattery | Free + IAP (Pro) | Yes | Yes (per reviews) | ? | 1 day free, full in Pro | Yes (sessions) | Estimated wear % | ? | ? | No | Proprietary |
| Battery Guru | Free + subscription | Yes | Yes | ? | 30 days free, more in Premium | Yes, with confidence label | System value or estimate | 11 | CSV, PDF, backup | No | Proprietary |
| Electron | Free + IAP/subscription | Yes | Yes (per user comment) | ? | ? (added, then partly rolled back) | "Current mAh" | Wear | ? | ? | No | Proprietary |
| DevCheck | Free + Pro IAP | No | Yes | ? | Pro (Battery Monitor) | ? (removed per reviews) | ? (removed per reviews) | Pro | ? | No | Proprietary |
| 3C Battery Manager | Free + IAP | Yes | Yes (mW) | Manual mA/µA setting | Yes, graphs | Yes | Aging | Yes (graph widgets paid) | ? | No | Proprietary |
| BatteryBot Pro | $2.99 one-time | No | ? | ? | Logs | No | Android status | 1x1, 4x1 | CSV | Yes | GPL-3.0 |
| Battery Monitor (Świstak) | $5.49 on Play; F-Droid/GitHub | No | Yes (V × I) | ? | Yes, charts | Remaining charge; more via Shizuku/root | Android status; more via Shizuku/root | Yes | CSV, JSON, auto | Yes | GPL-3.0+ |
| Wattz | Free | No | Yes | ? | Not listed | No | ? | ? | ? | Yes | MIT |
| Beam | Free | No | Yes | µA scalar + invert toggle | Not listed | No | ? | Yes | ? | Yes | MIT |
| Plus Plus Battery | Free | No | Yes | ? | Cycle count | Yes (no root: at 100%/0 mA) | Root: state of health | ? | ? | Yes | MIT |
| Charge Meter | Free (build from source) | No | Yes | Auto unit + sign heuristic, raw value shown | Saved tests | No | ? | ? | ? | Yes | MIT |

## Where VOLTAGE can be better

| Weakness seen in competitors | VOLTAGE feature |
|---|---|
| Ads, consent walls, subscriptions, paywalled history (Ampere, AccuBattery, Battery Guru, Electron, 3C) | Everything free; no ads, no IAP, no network permission, so no licence checks that fail offline |
| mA only, no voltage or watts; users confuse battery current with charger rating (Ampere) | Live W, V and mA with units on every number; a short "battery-side vs charger" explanation next to the W value |
| Wrong scale (×1000, ×2), fixed or stuck values, wrong sign (Ampere, 3C, Samsung API quirks) | Unit auto-detection (µA/mA) with a manual override; sign normalization by plug state, while keeping a real negative value under heavy load; "raw value" view; stale-value detection ("value not updating") |
| Health estimate presented as fact; needs a full 0→100% charge; disagrees with Android (AccuBattery, Battery Guru, 3C) | Show OEM cycle count (API 34+) and state of health (via optional Shizuku/ADB) first. Any estimate shows the number of sessions used and a confidence label. No requirement to charge to 100% |
| Logging stops silently when the OS kills the app (all apps) | Gap markers in history, a "monitoring was stopped" banner, and per-OEM steps (dontkillmyapp) |
| Short history unless paid (AccuBattery 1 day, Battery Guru 30 days) | Unlimited local session history with charge and discharge sessions, and charger/cable labels |
| No or paid export (most apps) | CSV/JSON export of sessions and raw samples |
| Time-to-full ignores 80% / adaptive charge limits (BatteryBot Pro review) | Time-to-target that uses a user-set or detected cap |
| Persistent notification that can't be hidden, or nagging about it (Ampere, Electron, BatteryBot) | Notification optional for live viewing; when history logging needs it, explain why and use the minimum priority |
| Updates remove features or force reconfiguration (DevCheck, Battery Guru, Electron) | Stable core screens; no feature removal without a changelog note |
