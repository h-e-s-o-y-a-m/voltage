# Changelog

## 2.0.0 — 2026-12-22

- New design: power by charge level is drawn as a mountain ridge, with your usual power behind the current charge. New icon and typeface, light and dark themes, matching widgets.
- Pages slide in and out smoothly, and fast double taps no longer open a page twice or leave an empty screen.
- History shows the ridge of every charge. The session comparison shows both sessions on one chart.
- Charging can be recorded even if Android does not tell the app that a charger was connected. Such a session may start late.
- If Android blocked detailed recording, it starts when you return to the Now screen after allowing background work.
- The time-to-full forecast can use your charging history. One long slow charge no longer distorts your usual power.
- Exports and backups are written to the end even if you leave the screen.
- Widgets no longer keep the old state when a charger is connected and removed within a minute.
- Deleting history or a session during recording no longer crashes the app.
- Restored backups no longer contain sessions that never end.
- The Now screen uses less processor time while charging.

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
