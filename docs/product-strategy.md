# Product strategy

Research behind these decisions: [market research](market-research.md), [competitor analysis](competitor-analysis.md), [user pain points](user-pain-points.md), [open-source apps](research/open-source-analysis.md). Current features: [README](../README.md#what-it-does).

## Who it is for

People who want to know what their phone's battery and charger actually do: whether a charger or cable is fast, how hot charging gets, how capacity changes over months. Enthusiasts get raw values and per-charger comparisons in Charging Lab.

## Positioning

Honest charging telemetry. The app shows what the phone reports or what can be computed from it, labels every number with its source and confidence, and does not invent values. It does not promise to extend battery life or "calibrate" the battery.

## Principles

- Battery-side power is never presented as charger output ([battery data sources](battery-data-sources.md)).
- Detailed recording is opt-in, runs only while charging and is visible as a notification.
- No internet permission, no accounts, no ads or trackers.

## Roadmap

1. USB-C meter drivers, starting with Bluetooth meters that have an open protocol, to show charger input power and charging efficiency.
2. OEM adapters verified on more devices: fast-charge flags, dual-cell detection, vendor battery-health fields.
3. A learned per-device charging curve for time to full.
4. Wear OS tile and quick-settings tile.
