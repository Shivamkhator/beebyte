# BeeByte Development Log

## 2026-12-08 — Project Initiation (M0 & M1) & Media/OLED Pivot

### Decisions Recorded

- **Branding:** Display name updated to **BeeByte** (`BeeByte`) with a pixelated Minecraft-style yellow `B` on pure black (`#000000`).
- **License:** Apache License 2.0 (`LICENSE`, `NOTICE`) — 100% free, permissive, patent-granting; clean-room policy enforced (no GPLv3 or unlicensed competitor code reused).
- **Minimum SDK:** Android 14 (API 34), `compileSdk = 36`, `targetSdk = 36`.
- **Overlay Strategy:** `WindowManager` (`TYPE_APPLICATION_OVERLAY` + `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`) hosted inside `OverlayForegroundService` (`foregroundServiceType="specialUse"`), with zero `INTERNET` permission and no `AccessibilityService` required.
- **Silent Service Notification Policy:** Removed `POST_NOTIFICATIONS` permission request from manifest and onboarding; channel configured as `IMPORTANCE_MIN` / silent so Android suppresses explicit status/shade banners while keeping the foreground service valid on Android 14–16.
- **Application ID:** `com.BeeByte.app` (debug suffix `.debug`).
- **Module Architecture:** `:app`, `:core:model`, `:core:activity`, `:core:designsystem`, `:core:animation`, `:core:overlay`, `:core:events`, `:core:data`.

### Features Verified in Build

- **OLED Pure-Black Theme:** `#000000` background, cards, window background, status/nav bars, and floating island surface.
- **Media Session Integration (`:core:events` + `:core:overlay`):**
  - `BeeByteNotificationListenerService` + `MediaSessionMonitor` tracks active system `MediaController` metadata & playback state.
  - Compact island displays Pixel `B` + scrolling song title on the left and animated Compose waveform bars on the right.
  - Tap toggles expanded media controls (`Previous`, `Play/Pause`, `Next`); hold (long-press) opens **BeeByte**.
- **Streamlined Settings & Positioning:** Horizontal (`-120..120 dp`) and Vertical (`-24..80 dp`) position sliders persisted to DataStore with live overlay updates.
- **Checks (`.\gradlew.bat test testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest`):**
  - `OverlayModelsTest`: 2 passed
  - `ActivityCoordinatorTest`: 3 passed
  - `MediaSessionMapperTest`: 3 passed
  - `HomeUiStateTest`: 2 passed
  - `lintDebug`, `assembleDebug`, `assembleDebugAndroidTest`: all passed (0 warnings).
