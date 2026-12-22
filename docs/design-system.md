# Design system

Source: [core/designsystem](../core/designsystem/src/main/kotlin/io/github/hesoyam/battery/designsystem). Screens use these components instead of raw Material widgets where one exists.

## Principles

- Numbers first. The main value on each screen is large and uses tabular figures, so digits do not jump while updating.
- Reliability is visible. Measured values can show their confidence (`TrustTag`) and source.
- Flat surfaces. Hierarchy comes from surface tone and spacing, not shadows.
- Every animation is finite, so a screen at rest draws no frames between readings. Durations and curves come from [Motion.kt](../core/designsystem/src/main/kotlin/io/github/hesoyam/battery/designsystem/theme/Motion.kt); the `StatusPill` pulse sets its own.
- Animations respect the system "Remove animations" setting (`LocalReduceMotion`).
- `Space` sets the screen margin (16 dp), panel padding (18 dp) and the gap between panels (12 dp).

## Colour

Dark and light themes; by default the app follows the system setting, and the user can pick one in Settings.

| Token | Dark | Use |
|---|---|---|
| `background` | `#0C0D0F` | Screen |
| `surface1` / `surface2` / `surface3` | `#141619` / `#1B1E22` / `#24282D` | Panels by emphasis |
| `textPrimary` / `textSecondary` / `textTertiary` | `#F2F4F5` / `#A3AAB1` / `#8A929A` | Text levels |
| `accent`, `charge`, `confirmed` | `#D4FF3A` | Charging power, primary actions, confirmed values |
| `discharge`, `estimated` | `#8FA6FF` | Discharge, estimated values |
| `possible`, `warm` | `#FFB648` | Weak evidence; battery 38–43 °C |
| `hot`, `danger` | `#FF5D5D` | Battery 43 °C and above; destructive actions |
| `cool` / `normal` | `#6CC7FF` / `#7FE0A0` | Battery below 15 °C / 15–38 °C |

The light theme uses the same roles with a darker accent (`#4F6B00`) for contrast. All values: [Color.kt](../core/designsystem/src/main/kotlin/io/github/hesoyam/battery/designsystem/theme/Color.kt).

## Typography

System sans-serif; `mono` is monospace. Number styles (`AppTheme.numbers`): `hero` 68 sp light, `large` 34 sp, `medium` 22 sp, `small` 15 sp, `axis` 11 sp for chart axes, `mono` 13 sp for raw values, all with tabular figures; `unit` 15 sp for unit labels.

## Shapes

Corner radii: 6, 10, 14, 20 (panels) and 28 dp.

## Components

| Component | Purpose |
|---|---|
| `Panel`, `GroupPanel` | Base container, tones 0–3, optional click; the same for full-width rows such as switches and links |
| `MetricCell` | Label, value and unit, or the reason when the value is missing |
| `TrustTag`, `StatusPill` | Confidence label; charging state, pulses three times when a live state begins |
| `KeyValueRow`, `SectionLabel`, `Hairline` | Lists of facts |
| `ChartLegend`, `IconBadge` | Names of the lines in a chart; icon in a tinted circle |
| `ChoiceChips` | Range pickers |
| `InfoPanel`, `InfoState` | Insights and hints; empty and waiting states with an action |
| `PowerGauge` | 270° power arc with an inner level arc; the power arc ignores changes under 1 % of the scale |
| `LineChart` | One or more series with gaps for missing data, a value readout for the touched point, optional secondary axis |
| `BinChart` | Median per bin with a 90th-percentile cap |

Reference screenshots of the components: [app/src/test/screenshots](../app/src/test/screenshots).
