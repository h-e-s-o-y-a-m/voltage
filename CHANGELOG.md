# Changelog

## Unreleased

- Redesigned screens: aligned panels and values, readable secondary text in both themes, status bar icons that follow the app theme.
- Charts have round axis steps and no longer block vertical scrolling. The session comparison shows both sessions on one chart.
- The Now screen uses less processor time while charging.
- Charging can be recorded even if Android does not tell the app that a charger was connected. Such a session may start late.
- Deleting history or a session during recording no longer crashes the app.
- The time-to-full forecast can use your charging history.
- Restored backups no longer contain sessions that never end.

## 0.1.0 — 2026-12-18

- Now screen: battery-side power, current, voltage, temperature, charging state with the reason, time to full or empty.
- Live monitor with 1-second charts and statistics for the chosen period.
- Charging sessions opened and closed by plug events; opt-in detailed recording while charging.
- History, session detail, session comparison, CSV and JSON export, JSON restore.
- Battery health: capacity estimated from sessions, reliability of the estimate, cycle count where reported.
- Charging diagnostics with recommendations.
- Charging Lab: raw platform values, device capabilities, power analyzer, charger comparison, optional Shizuku kernel values.
- Alerts at 80/90/100 %, overheat and charging complete, and a live charging notification; all require detailed recording.
- Three home-screen widgets.
- Automatic detection of the current unit and sign; readings taken while a full battery sits on a charger are ignored.
- English and Russian.
