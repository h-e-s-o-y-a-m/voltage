# Design system

Source: [core/designsystem](../core/designsystem/src/main/kotlin/io/github/hesoyam/battery/designsystem). Screens use these components instead of raw Material widgets where one exists.

## The landscape

Power by charge level is drawn as a mountain ridge: the horizontal axis is the charge level from 0 to 100 %, the height is battery-side power.

- The close ridge is the current charge or the opened session. The distant ridge is the usual power, taken from recorded sessions.
- On Now the sun or moon marks the current charge level. While charging it stands at the end of the close ridge. On battery there is no close ridge, and a dashed vertical line drops from the moon to the scale.
- Battery health draws capacity over time the same way, with a dashed horizontal line at the design capacity when it is known. The height there does not start at zero.
- In History every session is a small ridge. All rows share one charge scale and one power scale, so they can be compared by position and height. A session without a recorded curve is a low flat strip.
- In the large widget the ridge is the charge level over the last 3 hours.

Now and the widgets use the `skyCharge` sky (sunset) while the phone is plugged in and `skyRest` (night) on battery. Battery health uses `skyHealth` (blue). All other screens use `skyCharge`. The light theme has morning versions of the same three skies.

## Principles

- Numbers first. The main value of a screen is large and uses tabular figures, so digits do not jump while updating.
- Reliability is visible. An estimated value has a `TrustTag`, or the word "estimated" in its label or note where a tag does not fit.
- Groups (`Section`) have no background, border or shadow. Distance separates them: 30 dp between groups, 16 dp at the screen edge (`Space`). Only `Notice`, `ChoiceStrip` and dialogs have a background.
- Every animation is finite, so a screen at rest draws no frames between readings. Durations and curves: [Motion.kt](../core/designsystem/src/main/kotlin/io/github/hesoyam/battery/designsystem/theme/Motion.kt).
- Pages slide over the screen they were opened from; tabs fade into each other. With the system "Remove animations" setting pages fade too (`LocalReduceMotion`).

## Colour

Dark and light themes; by default the app follows the system setting, and the user can pick one in Settings. Widgets always use the dark theme.

| Token | Dark | Light | Use |
|---|---|---|---|
| `background` | `#17153A` | `#FAF7FC` | Screen |
| `surface2` / `surface3` | `#231F4D` / `#342D66` | `#F0EAF6` / `#E4DAF0` | Notices, choice strips, dialogs; secondary buttons, selected tab indicator |
| `textPrimary` / `textSecondary` | `#FBF7FF` / `#CDC4E6` | `#231A45` / `#5A5078` | Text on the page |
| `onSky` / `onSkyDim` | `#FFFFFF` / `#EADFF5` | `#231A45` / `#443A66` | Text on the sky |
| `accent` | `#FFE1A3` | `#5B3A8C` | Primary buttons, selection, icons of link rows, highlighted notes, capacity points |
| `charge` | `#FFB27A` | `#B9475F` | Power while charging, charge level, first compared session |
| `discharge` | `#8FBCEB` | `#2F66B0` | Power on battery, current, second compared session, informational status |
| `cool` | `#8FBCEB` | `#2F66B0` | Battery below 15 °C |
| `normal` | `#8FD9B0` | `#1F7A4F` | Check passed |
| `warm` | `#FFC95C` | `#935600` | Needs attention, battery at 38–43 °C, temperature charts |
| `hot` | `#FF9A9A` | `#B3262B` | Problem, battery at 43 °C and above |
| `danger` | `#FF9A9A` | `#B3262B` | Destructive actions |

Each sky is a set of its own colours, including its ridges and sun or moon. `ridges` colours the History rows, newest first. All values: [Color.kt](../core/designsystem/src/main/kotlin/io/github/hesoyam/battery/designsystem/theme/Color.kt).

## Typography

Geologica in four weights, bundled with the app ([source and licence](../core/designsystem/FONTS.md)). Styles: [Type.kt](../core/designsystem/src/main/kotlin/io/github/hesoyam/battery/designsystem/theme/Type.kt).

| Text style (`MaterialTheme.typography`) | Size | Use |
|---|---|---|
| `titleLarge` | 21 sp | Screen title |
| `titleSmall` | 19 sp | Group title |
| `titleMedium` | 16 sp | Emphasised line |
| `bodyMedium` / `bodySmall` | 15 / 13 sp | Text and row names / notes |
| `labelLarge` / `labelSmall` | 15 / 12 sp | Buttons / tags |

| Number style (`AppTheme.numbers`) | Size | Use |
|---|---|---|
| `hero` | 96 sp, light | Main value of a screen |
| `large` | 26 sp | Totals in History |
| `medium` | 20 sp | Values in rows and cells |
| `small` | 16 sp | Values written in words, columns of a comparison |
| `unit` | 14 sp | Units next to a number |
| `axis` | 12 sp | Chart scales |
| `mono` | 13 sp, monospace | Raw platform values |

All number styles except `unit` use tabular figures.

## Shapes

Buttons and tags are pills. `Notice` and `ChoiceStrip` use `MaterialTheme.shapes.large` (24 dp). The other sizes of `AppShapes` apply to Material components such as dialogs and menus.

## Components

| Component | Purpose |
|---|---|
| `Modifier.sky`, `RidgeScene`, `RidgeRow` | Sky behind a header; landscape; one session as a row of a list |
| `Section`, `SectionLabel`, `Hairline` | Group of related content, its title, line between rows |
| `ValueRow` | Name, value and unit in a row, with an optional explanation and tag |
| `MetricCell` | Value over its label in a grid, or the reason when the value is missing |
| `RawRow` | Platform field as Android returned it |
| `TrustTag` | Mark of a value that is not a direct reading |
| `AppButton` | Primary or secondary button |
| `ChoiceStrip` | Single choice; options stack when they do not fit side by side |
| `Notice` | Explains a state and may offer an action: no data yet, recording blocked |
| `ChartLegend` | Names of the ridges or lines |
| `LineChart` | One or more series with gaps for missing data and a value readout for the touched point |
| `BinChart` | Median per bin with a 90th-percentile cap |

Building blocks of screens are in [Components.kt](../app/src/main/kotlin/io/github/hesoyam/battery/ui/Components.kt):

| Component | Purpose |
|---|---|
| `ScreenList` | Base of a screen: title, sky, main value and landscape over a scrolling list |
| `HeroRow`, `HeroNote` | Main value on the sky with lines under it; secondary line |
| `NavRow`, `SwitchRow` | Row that opens a page; row with a switch |
| `Strip` | Chart of one metric over time with its current value and range |
| `Note`, `NoteItem` | Explanatory text; the same as an item of `ScreenList` |

Component screenshots and how to record them: [testing](testing.md#reference-screenshots).
