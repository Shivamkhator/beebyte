# BeeByte Design System (v1.0)

> **Philosophy:** Modern, minimal, high-contrast where it floats, and unmistakably native to Material 3 in Settings—without generic boilerplate.

---

## 1. Colour System

BeeByte separates **Floating Island Surfaces** (always crisp and legible over any app wallpaper or bright screen) from **Companion App Surfaces** (Settings, Onboarding, Calibrator).

### Floating Island Surface Tokens

- `IslandSurface`: `#0B0C0F` (deep obsidian charcoal; blends seamlessly with hardware punch-holes while preserving subtle edge separation over pure black apps)
- `IslandSurfaceElevated`: `#16181F` (expanded card containers / media controls)
- `IslandBorder`: `rgba(255, 255, 255, 0.10)` (`1.dp` hairline border so the pill remains defined over dark wallpapers)
- `IslandOnSurface`: `#F5F7FA`
- `IslandOnSurfaceMuted`: `#9AA3B2`
- **Semantic Accents:**
  - `BeeByteHoney` (Primary Brand / Active Highlight): `#FFB830`
  - `BeeByteMint` (Charging / Success / Ready): `#2EE59D`
  - `BeeByteCoral` (Urgent / Call / Error / Revoked): `#FF5C6C`
  - `BeeByteAzure` (Navigation / Media / Info): `#4DA6FF`

### Companion App Tokens (Material 3)

- Supports **Light** and **Dark** appearance (plus optional Dynamic Color toggle in P3).
- Default dark background: `#0F1115`, surface container: `#171A21`, primary accent: `#FFB830` (Honey Gold) with deep `#1D1300` on-primary for crisp contrast.
- Default light background: `#F8F9FC`, surface container: `#FFFFFF`, primary accent: `#C77700` for WCAG AA contrast on light surfaces.

---

## 2. Typography

Uses clean geometric/humanist system sans-serif (`FontFamily.SansSerif`) with tabular numerals (`fontFeatureSettings = "tnum"`) for timers, battery percentages, and media durations so numbers never jitter as they tick.

| Role            | Size / Line Height | Weight          | Usage                                             |
| :-------------- | :----------------- | :-------------- | :------------------------------------------------ |
| `displayTitle`  | `28.sp / 34.sp`    | SemiBold        | Onboarding hero titles                            |
| `sectionTitle`  | `18.sp / 24.sp`    | SemiBold        | Settings section headers, Expanded island title   |
| `islandPrimary` | `13.sp / 16.sp`    | Medium          | Compact pill primary label                        |
| `islandMeta`    | `11.sp / 14.sp`    | Medium (`tnum`) | Compact pill timer / percentage / secondary badge |
| `bodyDefault`   | `15.sp / 22.sp`    | Normal          | Descriptions, health-check explanations           |
| `labelChip`     | `12.sp / 16.sp`    | SemiBold        | Status badges (`Granted`, `Missing`, `Active`)    |

---

## 3. Spacing Scale (4 dp Grid)

- `xs = 4.dp` — tight icon-to-text gaps inside compact pill
- `sm = 8.dp` — standard inline element spacing
- `md = 12.dp` — compact card internal padding
- `lg = 16.dp` — screen horizontal margin & card padding
- `xl = 24.dp` — section separation
- `xxl = 32.dp` — onboarding vertical rhythm

---

## 4. Shapes & Concentric Geometry

- **Compact Pill:** `RoundedCornerShape(percent = 50)` (true capsule) with minimum touch-safe height `36.dp` (visual pill `32.dp`–`36.dp`).
- **Expanded Island:** `RoundedCornerShape(28.dp)` (`Continuous` visual feel; nested inner buttons/cards use `16.dp` or `12.dp` so inner radii stay concentric with `outerRadius - padding`).
- **Companion Cards:** `RoundedCornerShape(20.dp)` with `1.dp` subtle outline (`outlineVariant`).

---

## 5. Elevation & Layering

- **Floating Island:** Relies on `WindowManager` elevation + crisp `1.dp` subtle hairline border + dark scrim contrast rather than heavy muddy drop shadows that clip awkwardly at `WindowManager` bounds.
- **Companion App:** Tonal elevation (`Surface` hierarchy) + `1.dp` hairline borders instead of heavy legacy shadows.

---

## 6. Animation Principles

1. **Width Leads Height (and Height Leads Collapse):** Expanding feels organic when horizontal stretch settles slightly faster or with higher stiffness than vertical growth.
2. **Interruptible Spring Physics:** Never use fixed-duration linear tweens for island morphing. Use `spring(dampingRatio = 0.72f, stiffness = 420f)` for Snappy/Bouncy presets and `dampingRatio = 0.92f, stiffness = 500f` for Smooth.
3. **Velocity Preservation:** Tapping rapidly mid-transition must smoothly reverse without snapping.
4. **Reduced Motion Respect:** When system `AnimatorDurationScale == 0` or user enables _Instant / Reduced Motion_, switch to fast crossfades (`100ms`) with zero overshoot.

---

## 7. Component Styles

- **Island Pill:** Dark capsule, single primary icon/dot on the left, concise label/metric on the right, avoiding clutter inside the cutout zone.
- **Permission Health Row:** Status icon + clear plain-language title + current state pill (`Ready` / `Action Needed`) + one-tap action button.
- **Settings Toggle Card:** Group related controls inside rounded cards with subtle dividers, clear subtitles explaining _why_ a setting exists, and zero boilerplate Android `PreferenceScreen` styling.
