# Design system — VANTA Live V1

The approved V1 identity is intentionally not generic Material. Material 3 is
the underlying framework, heavily re-themed.

## Colour tokens

| Token | Hex | Usage |
| --- | --- | --- |
| Background | `#070710` | App canvas |
| Secondary background | `#0D0D1B` | Navigation, chrome |
| Surface | `#141426` | Panels, cards |
| Elevated surface | `#1B1B31` | Sheets, raised rows |
| Border | `#292941` | Hairlines, panel outlines |
| Primary purple | `#7C3AED` | Selection, primary actions |
| Electric purple | `#A855F7` | Brand gradient start |
| Cyan | `#22D3EE` | Accent, focus, live values |
| Text | `#F8FAFC` | Primary text |
| Secondary text | `#A1A1B5` | Supporting text |
| Live | `#FF1744` | REC, destructive |
| Success | `#10B981` | Audio-safe zone, success |

Gradients are restricted to the brand action (purple → cyan), the live record
control, and subtle stage/panel washes. No heavy blur or stacked shadows.

## Type

System sans-serif with tight display tracking, semibold titles, and a compact
11–13 sp body. Small uppercase labels carry a 1 sp letter-spacing to read as
broadcast hardware labels. Timers use monospace for stable width.

## Spacing and shape

- Spacing scale: 2, 4, 8, 12, 16, 20, 28 dp.
- Radii: 10/14/18/24 dp and full pills.
- Touch targets: 36–48 dp minimum; primary actions are 52–62 dp tall.
- Panels use a 20 dp radius, 1 dp border and a vertical surface gradient.

## Components

- `VantaMark`, `VantaWordmark`, `LiveBadge` — original vector brand.
- `VantaPanel`, `SectionLabel`, `StatPill`, `StatusPill`, `MiniChip`.
- `VantaButton`, `GradientActionButton`, `ToolButton`, `VantaIconButton`.
- `VantaSlider`, `AudioMeter`, `ToggleRow`, `ChoiceChip`.
- `SourceTypeBadge`, `SceneCard`, `StagePreview`, `EmptyState`, `InfoNote`.
- `VantaIcon` — custom stroke glyph set (no icon font dependency).

## Screen rules

- Portrait first; bottom navigation. Landscape wide layouts use a rail and
  two-column Studio/editor.
- Preview is prominent but never pushes transport controls off-screen; every
  panel scrolls.
- Go Live is the most prominent action (purple → cyan), Record is a distinct
  red live control.
- Planned functionality is labelled; unsupported source types are dimmed and
  non-clickable.
- Animations are short and light; no continuous heavy effects. The mixer meter
  updates are throttled to keep low-end devices smooth.
