# Competitor Feature & Architecture Comparison

**Purpose:** Evaluate four existing Android Dynamic Island / Live Activity projects to understand proven patterns, architectural pitfalls, licensing constraints, and differentiation opportunities for **BeeByte**.

> **Important Legal & Clean-Room Note:** BeeByte will be developed from scratch using original code and assets. We do **not** copy source code, layouts, or proprietary assets from any competitor project—especially projects without an explicit permissive license or under copyleft licenses incompatible with Apache License 2.0.

---

## 1. Projects Studied

| Project                               | Author / Repo                                                      | Primary Stack                                                          | License                                                              | Public Source Status                                   |
| :------------------------------------ | :----------------------------------------------------------------- | :--------------------------------------------------------------------- | :------------------------------------------------------------------- | :----------------------------------------------------- |
| **Dynamic-Island-**                   | `Arusaky/Dynamic-Island-`                                          | Kotlin, Jetpack Compose                                                | **No explicit `LICENSE` file** (All Rights Reserved by default)      | Public GitHub repo                                     |
| **SmartIsland**                       | `agupta07505/SmartIsland`                                          | Kotlin 2.0+, Jetpack Compose, Material 3, Hilt, MVI, DataStore, SQLite | **GNU GPLv3** (Copyleft)                                             | Public GitHub repo                                     |
| **DroidBubble (`Bubble`)**            | `Shikateki/DroidBubble-New` (companion: `droidtools`)              | Kotlin, Jetpack Compose, Material 3                                    | **MIT License** (Permissive)                                         | Public GitHub repo                                     |
| **Island (`dynamic-island-android`)** | `Arnav-Dugad/dynamic-island-android` (case study: `arnavdugad.in`) | Kotlin, Jetpack Compose                                                | **No publicly indexed OSS `LICENSE`** (treat as All Rights Reserved) | Portfolio case study & APKs; repo not publicly indexed |

### License Reuse Implications for BeeByte (Recommended: Apache License 2.0)

- **`Arusaky/Dynamic-Island-`**: No repository license means copyright remains with the author; **do not reuse code or assets**. (Note: third-party assets referenced in its attributions, such as Ionicons under MIT and Inter under SIL OFL 1.1, have their own upstream licenses.)
- **`agupta07505/SmartIsland`**: Licensed under **GNU GPLv3**. GPLv3 is a strong copyleft license and is **incompatible** with incorporating code into an Apache-2.0-licensed application unless the entire project becomes GPLv3. **Do not reuse any code.**
- **`Shikateki/Bubble` (`DroidBubble-New`)**: Licensed under **MIT**, which is permissive and compatible with Apache 2.0 (with copyright/notice preservation if anything were reused). Still, BeeByte will write clean-room original code.
- **`Arnav-Dugad/dynamic-island-android` ("Island")**: No public OSS license found. **Do not reuse code or assets**; study published architectural concepts only.

---

## 2. Architecture, Overlay & Permissions Comparison

| Dimension                  | Arusaky `Dynamic-Island-`                                                                  | `SmartIsland`                                                                                                                      | `DroidBubble` (`Shikateki`)                                      | `Island` (`Arnav-Dugad`)                                    |
| :------------------------- | :----------------------------------------------------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------- | :--------------------------------------------------------------- | :---------------------------------------------------------- |
| **Min Android Target**     | Modern Android (Android 13+ Restricted Settings workaround needed)                         | Android 8.0+ (API 26+)                                                                                                             | Android 13+                                                      | Android 11+ (API 30+)                                       |
| **Overlay Mechanism**      | `WindowManager` + `AccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY`)                    | `WindowManager` (`SYSTEM_ALERT_WINDOW`) + Foreground Service                                                                       | `WindowManager` (`SYSTEM_ALERT_WINDOW`) + `AccessibilityService` | `WindowManager` overlay (no `AccessibilityService`)         |
| **Accessibility Service**  | **Required**                                                                               | Optional / auxiliary                                                                                                               | **Required** (edge touches, gestures, screenshots)               | **Not used**                                                |
| **Notification Access**    | Required (`NotificationListenerService`)                                                   | Required (`NotificationListenerService`)                                                                                           | Required (`NotificationListenerService`)                         | Required (`NotificationListenerService`)                    |
| **Shizuku Support**        | Optional (used for Face ID unlock events)                                                  | Optional (streamlined permissions)                                                                                                 | No                                                               | No                                                          |
| **Internet / Privacy**     | Local-first, zero ads                                                                      | **No general `INTERNET` permission** (opt-in GitHub update check only), local-only                                                 | Local-first, zero ads                                            | **No `INTERNET` permission**, zero root, zero accessibility |
| **Touch & Input Handling** | Accessibility overlay touch handling; occasional haptic/touch lag under OEM battery savers | Dynamic focus switching (`FLAG_NOT_FOCUSABLE` ↔ `FLAG_ALT_FOCUSABLE_IM`) for inline replies; touch pass-through bounds workarounds | Programmatic touch pass-through outside island bounds            | Single Compose renderer with local interaction handling     |
| **State Management**       | Event-driven service + Compose state                                                       | Clean Architecture + MVI + Repository + Hilt + `StateFlow` + Mutexes                                                               | State-driven Compose UI + broadcasts/listeners                   | Local activity sources + `MediaSession` + local API         |

---

## 3. Feature & Customization Matrix

| Capability                           | Arusaky `Dynamic-Island-`                                                              | `SmartIsland`                                                                      | `DroidBubble`                                                  | `Island` (`Arnav-Dugad`)                                                                    |
| :----------------------------------- | :------------------------------------------------------------------------------------- | :--------------------------------------------------------------------------------- | :------------------------------------------------------------- | :------------------------------------------------------------------------------------------ |
| **Media Playback & Art**             | Multiple player skins (One UI, Waves), vinyl spin, beat visualizer, lyrics, cover glow | Artwork, controls, Material 3 styling                                              | Artwork, equalizer, scrubbable timeline, dynamic tint          | `MediaSession` integration, One UI blending                                                 |
| **Notifications**                    | Rich previews                                                                          | Interactive cards + inline replies + searchable SQLite history                     | Expandable heads-up + quick reply                              | Notification listener integration                                                           |
| **Calls, Timers, Battery**           | Calls, timers, stopwatch, battery, Wi-Fi/USB/headphones                                | Calls, timers, stopwatch, battery, hotspot/tethering                               | Charging wattage, ambient charging, screen recording indicator | Calls, timers, charging, flashlight                                                         |
| **Downloads / Navigation**           | Supported via notifications                                                            | Downloads/uploads, turn-by-turn navigation                                         | Progress bar + % for downloads/transfers                       | Delivery tracking, meetings                                                                 |
| **Multiple Simultaneous Activities** | Queue/priority switching                                                               | Multi-event rules (~30 toggles)                                                    | **Dual Island Split** (two bubbles side-by-side)               | Metaball split transition effects                                                           |
| **Idle State**                       | Cutout pill                                                                            | Rotating idle widgets (clock, weather, net speed, battery, next alarm)             | Zero-width collapse into cutout                                | Concentric cutout pill                                                                      |
| **Animation System**                 | Spring, jelly, smooth, instant styles; occasional notch-mode stutter                   | Smooth M3 Compose transitions + unlock animations                                  | Spring-based expand/collapse & split                           | **Analytic damped spring physics** (interruptible, velocity-preserving, width-leads-height) |
| **Customization**                    | 0.1 dp positioning, Liquid Glass blur, dynamic palettes                                | Portrait/landscape profiles, rotation veil, Liquid Glass, font size, per-app rules | Width/height/corner radius/offsets, per-app black/whitelists   | Dedicated cutout calibration screen, Full/Lite flavors                                      |
| **OEM Mitigation**                   | Manual user guidance                                                                   | Built-in **OEM Device Rules Engine** for Xiaomi/Samsung/ColorOS/Vivo/Huawei        | Manual settings + per-app rules                                | Galaxy S23+ / One UI focus; Lite flavor for Play Protect                                    |

---

## 4. Open-Source & Contributor Structure

- **`Arusaky/Dynamic-Island-`**: Active community translations and issue tracking, though no formal license/contribution contract.
- **`agupta07505/SmartIsland`**: Strongest contributor tooling among the four—clear MVI + Hilt structure, localized `values-<locale>` resources with helper scripts, PR/issue automation.
- **`Shikateki/DroidBubble-New`**: Standard GitHub fork/PR workflow; clean MIT licensing.
- **`Arnav-Dugad/dynamic-island-android`**: Strong CI/CD engineering (GitHub Actions for unit tests, product flavors, and signed release APK verification), though source/license availability is limited.

---

## 5. Key Takeaways & How BeeByte Will Differentiate

### What Existing Projects Do Well

1. **No-Accessibility / No-Internet Privacy (`Island`, `SmartIsland`)**: Avoiding `AccessibilityService` as a hard requirement and avoiding `INTERNET` permission builds massive user trust and reduces Android 13+ "Restricted Settings" sideloading friction.
2. **Dynamic Focus Switching (`SmartIsland`)**: Switching `WindowManager` flags between non-focusable pass-through and `FLAG_ALT_FOCUSABLE_IM` only when typing enables inline actions without breaking underlying app touches.
3. **Interruptible Spring Physics & Cutout Calibration (`Island`, `DroidBubble`)**: Frame-rate-independent spring animations and dedicated cutout calibration screens prevent awkward misalignment across diverse Android punch-holes.
4. **OEM Survival Awareness (`SmartIsland`)**: Explicitly guiding users on HyperOS/MIUI, One UI, ColorOS, FuntouchOS, and MagicOS background restrictions is essential for real-world reliability.

### Common Gaps & Limitations Across Competitors

1. **Tightly Coupled Monoliths**: Feature/event parsing and UI rendering are often intertwined, making it hard for contributors to add a new live activity (e.g., a new delivery tracker or timer source) safely.
2. **Inconsistent Multi-Activity Handling**: Some rely on simplistic last-in-wins replacement; others struggle with touch targets when splitting bubbles.
3. **Accessibility Service Over-Reliance**: Requiring `AccessibilityService` just to draw an overlay causes Play Protect warnings, Android 13+ restricted-setting blocks, and privacy skepticism.
4. **Testing & Stability Debt**: Many community overlays lack unit tests for state/priority engines, rotation/insets edge cases, and lifecycle recovery tests.
5. **Missing Open-Source Governance**: Lack of clear plugin/extension boundaries, ADRs, security policies, or permissive Apache-2.0 licensing with patent protection.

### BeeByte Differentiation Strategy

1. **Privacy-First by Construction**: Zero `INTERNET` permission in core builds; `SYSTEM_ALERT_WINDOW` + `NotificationListenerService` as core permissions; **no `AccessibilityService` required** for core functionality.
2. **True Plugin-Friendly Activity Contract**: Every live activity type implements a clean, isolated `LiveActivityProvider` / `ActivitySpec` contract so contributors can add new activity types in isolated packages/modules without touching the overlay engine.
3. **Deterministic Activity Priority & Multi-Activity Engine**: Testable, pure-Kotlin state machine managing concurrent activities, priority preemption, pill splitting/switching, and clean state restoration.
4. **Physics-First Compose Animation Engine**: Interruptible, velocity-preserving spring transitions tuned for 60/90/120Hz displays with reduced-motion accessibility support.
5. **Cross-OEM Compatibility Layer**: First-class `DisplayCutout` auto-detection + interactive calibration + OEM-specific background/autostart diagnostics built into onboarding and health checks.
6. **Production OSS Standards**: Apache 2.0 license (pending PO confirmation), modular architecture, comprehensive test suite, and automated GitHub Actions CI + signed APK releases.
