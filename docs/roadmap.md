# BeeByte Development Roadmap

**Cadence Constraint:** ~2 hours/day (~10–14 hours/week).  
**Principle:** Every milestone keeps the repository buildable, tested, documented, and cleanly committed to Git.

---

## Milestone Overview

| Milestone | Priority | Focus                                                                                  | Est. Hours | Target Days (at 2h/day) |
| :-------- | :------- | :------------------------------------------------------------------------------------- | :--------: | :---------------------: |
| **M0**    | Setup    | Environment readiness, Git/OSS scaffolding, CI baseline                                |     2h     |          1 day          |
| **M1**    | **P0**   | Project skeleton, Design System v1, Permissions Onboarding, Static Overlay Pill        |     6h     |         3 days          |
| **M2**    | **P0**   | Spring Animation Engine, Compact ↔ Expanded transitions, Drag & Cutout Calibration     |     8h     |         4 days          |
| **M3**    | **P0**   | Overlay Lifecycle Hardening (rotation, process death, boot restore, OEM battery guide) |     6h     |         3 days          |
| **M4**    | **P1**   | Activity Manager v1 + Charging/Battery Monitor + Local Timer/Stopwatch                 |     8h     |         4 days          |
| **M5**    | **P1**   | Notification Listener Service + Rich Notification Previews + Per-App Filters           |     8h     |         4 days          |
| **M6**    | **P1**   | Media Playback Integration (`MediaSession`, album art, playback controls)              |     8h     |         4 days          |
| **M7**    | **P2**   | Multi-Activity Engine (Priority preemption, Dual Split pill, Swipe switching)          |     8h     |         4 days          |
| **M8**    | **P2**   | Calls, Downloads & Supported Navigation/Delivery Integrations                          |     8h     |         4 days          |
| **M9**    | **P3**   | Deep Customization Engine (Themes, shapes, sizes, gestures, animation styles)          |    10h     |         5 days          |
| **M10**   | **P4**   | Signed GitHub Releases pipeline, Plugin/Extension SPI, Device Matrix QA                |     8h     |         4 days          |

---

## Detailed Milestone Breakdown

### M0: Environment, Repository & OSS Governance (2h) — `DONE`

- **Dependencies:** Confirmed license, package ID, SDK targets; JDK 21 + Android SDK CLI installed locally.
- **Deliverables:**
  - Git initialization + `.gitignore` + `LICENSE` (Apache 2.0) + `NOTICE`.
  - `README.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `docs/development.md`.
  - `.github/` issue templates (bug, feature), PR template, CI & Release workflows.
- **Acceptance Criteria:** Repository structure matches OSS checklist; no secrets or local machine paths committed.

### M1: Foundation Skeleton, Design System & Basic Overlay (6h) — `IMPLEMENTED (Pending Device Install)`

- **Dependencies:** M0.
- **Deliverables:**
  - Multi-module Gradle Kotlin DSL project (`libs.versions.toml`, Hilt, Compose BOM, Material 3, DataStore).
  - `docs/design-system.md` + `:core:designsystem` tokens (colors, typography, shapes, spacing).
  - Onboarding & Permission Gate UI (`SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`).
  - `OverlayForegroundService` rendering a clean compact pill in `WindowManager`.
  - GitHub Actions CI workflow (`./gradlew testDebugUnitTest lintDebug assembleDebug`).
- **Acceptance Criteria:**
  - App builds cleanly and passes unit tests + Compose UI tests for onboarding/status screen.
  - App installs on physical Android device, grants overlay permission, and shows/hides the floating pill reliably.
- **Testing:** Unit tests for permission state logic; Compose UI test for onboarding card; manual device check on physical phone.

### M2: Animation Engine, Expand/Collapse & Interactive Positioning (8h)

- **Dependencies:** M1.
- **Deliverables:**
  - `:core:animation` spring physics specs + reduced-motion fallback.
  - Compact ↔ Expanded state transitions on tap/long-press.
  - Drag-to-reposition + Cutout Calibration screen with DataStore persistence (`:core:data`).
  - Pass-through touch verification (touches outside the island never block underlying apps).
- **Acceptance Criteria:**
  - Smooth 60/120Hz expand/collapse without jank or clipping.
  - Custom X/Y/width offsets survive app restart.
- **Testing:** Compose animation/state tests; DataStore repository unit tests; real-device touch conflict test over launcher, browser, and keyboard.

### M3: Overlay Lifecycle & Cross-OEM Hardening (6h)

- **Dependencies:** M2.
- **Deliverables:**
  - Portrait/landscape profile switching and rotation handling.
  - Optional boot-completed restore (`RECEIVE_BOOT_COMPLETED`, user-toggleable).
  - Permission revocation detection (graceful stop & re-prompt without crash).
  - System Health / OEM Battery Optimization guidance screen.
- **Acceptance Criteria:**
  - Zero crashes on screen rotation, permission toggle in Android Settings, or service kill/restart.
- **Testing:** Instrumented lifecycle & configuration change tests; manual process-kill & rotation stress tests on device.

### M4: Activity Manager Core, Battery/Charging & Timer/Stopwatch (8h)

- **Dependencies:** M3.
- **Deliverables:**
  - Pure-Kotlin `:core:activity` state engine (`ActivityCoordinator`, priority tiers, TTL auto-collapse).
  - Battery & charging monitor (`ACTION_POWER_CONNECTED`, level/wattage/status where exposed).
  - Built-in local Timer & Stopwatch live activity.
- **Acceptance Criteria:**
  - Plugging in charger triggers transient island animation and cleanly restores prior state.
  - Timer ticks accurately in compact and expanded views.
- **Testing:** Exhaustive JVM unit tests for `ActivityCoordinator` (priority, TTL, concurrent updates).

### M5: Notification Listener & Notification Previews (8h)

- **Dependencies:** M4.
- **Deliverables:**
  - `BeeByteNotificationListenerService` with strict on-device filtering.
  - Compact & expanded notification preview cards (dismiss, open app, optional quick action).
  - Per-app allowlist/blocklist persisted in DataStore.
- **Acceptance Criteria:**
  - Posting/removing a system notification updates and clears the island cleanly.
  - Blocked apps never surface on the island.
- **Testing:** Unit tests for notification parser & per-app filter; device verification with messaging/email notifications.

### M6: Media Playback Integration (8h)

- **Dependencies:** M5.
- **Deliverables:**
  - `MediaSessionManager` monitor tracking active players (Spotify, YouTube Music, local players).
  - Compact album art + subtle waveform/progress indicator; expanded artwork + play/pause/next/prev/seek.
- **Acceptance Criteria:**
  - Media controls sync bidirectionally with system media session without memory leaks from bitmaps.
- **Testing:** Unit tests for media state mapping; device testing across multiple media apps and lock/unlock transitions.

### M7: Multi-Activity Orchestration & Switching (8h)

- **Dependencies:** M6.
- **Deliverables:**
  - Dual-island split presentation when 2 activities are active (e.g., media + timer).
  - Horizontal swipe gesture to cycle between queued active activities.
  - Deterministic conflict resolution & state restoration tests.
- **Acceptance Criteria:**
  - Starting a timer during music playback shows both cleanly; dismissing one smoothly collapses back to single mode.
- **Testing:** Property/table-driven JVM tests for multi-activity transitions; UI tests for split layout.

### M8: Calls, Downloads & Navigation/Delivery Integrations (8h)

- **Dependencies:** M7.
- **Deliverables:**
  - Incoming/ongoing call live activity (graceful fallback via notifications if call permission declined).
  - Ongoing download progress bar parsing.
  - Navigation / delivery progress activity parsers for supported apps.
- **Acceptance Criteria:**
  - Calls preempt lower-priority activities and restore them when the call ends.
- **Testing:** Parser unit tests using captured real-world `StatusBarNotification` fixtures; physical device call & download tests.

### M9: Customization Engine & Polish (10h)

- **Dependencies:** M8.
- **Deliverables:**
  - Custom themes (Dark, Light, Material You, High-Contrast, optional Glass effect where API 31+ supports).
  - Shape & size presets (Pill, Notch-hug, Rounded Rect) + fine dp sliders.
  - Animation style presets + custom tap/long-press/swipe gesture actions.
  - Polished Settings UI following `docs/design-system.md`.
- **Acceptance Criteria:**
  - Every customization updates the live island immediately with zero service restart required.
- **Testing:** DataStore migration tests; UI tests for settings flows.

### M10: Signed Releases & Plugin Architecture (8h)

- **Dependencies:** M9.
- **Deliverables:**
  - Stable `:core:activity` SPI (`ActivityPlugin`) and documentation for external contributors adding new activity modules.
  - GitHub Actions Release workflow building signed APKs from tag pushes using GitHub Secrets (never committing keys).
  - Full pre-release regression checklist across Android versions and OEM profiles.
- **Acceptance Criteria:**
  - Tagged release produces a verifiable, installable signed APK attached to GitHub Releases.
