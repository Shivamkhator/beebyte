# BeeByte Technical Architecture

> **Status:** Draft v1.0 (Pending Product Owner confirmation on marked architectural decisions)

BeeByte is designed as a modular, privacy-first, locally executed Android application written in **Kotlin** and **Jetpack Compose (Material 3)**. The architecture strictly separates Android OS window/event plumbing from pure-Kotlin domain logic so core state machines can be unit-tested without an emulator and external contributors can add new live activities in isolation.

---

## 1. Module Structure & Responsibilities

```text
BeeByte/
├── app/                   # Application entry, Hilt wiring, Settings/Onboarding Activities, FGS & Manifest
├── core/
│   ├── model/             # Pure Kotlin domain models: LiveActivity, Priority, IslandState, Preferences
│   ├── designsystem/      # BeeByte theme, color tokens, typography, shapes, spacing, spring presets
│   ├── animation/         # Reusable spring physics specs, morphing containers, reduced-motion support
│   ├── overlay/           # WindowManager controller, ComposeView lifecycle bridge, touch/drag, cutout math
│   ├── activity/          # ActivityManager engine: concurrent slots, priority rules, queues, TTLs
│   ├── events/            # Android system monitors (Battery, Media, Notifications, Calls, Timers)
│   └── data/              # DataStore Preferences, customization repositories, optional Room DB (P2+)
└── feature/               # (P1+) Isolated activity UI renderers & settings screens per activity domain
```

### Module Responsibilities

1. **`:core:model` (Pure Kotlin / JVM)**
   - Zero Android framework dependencies.
   - Defines `LiveActivity`, `ActivityCategory`, `ActivityPriority`, `IslandPresentationMode` (`Hidden`, `Idle`, `Compact`, `Expanded`, `DualSplit`), `IslandConfig`, and `OverlayGeometry`.
2. **`:core:designsystem` (Android Library + Compose)**
   - Material 3 dynamic/custom color schemes (dark & light), typography scale, concentric corner radii, spacing tokens, and semantic surface styles (e.g., high-contrast capsule vs. subtle frosted glass where supported).
3. **`:core:animation` (Android Library + Compose)**
   - Spring stiffness/damping presets (`Bouncy`, `Snappy`, `Smooth`, `Instant` / Reduced Motion).
   - Width-leads-height expansion choreography, interruptible velocity-preserving transitions, and container morphing primitives.
4. **`:core:overlay` (Android Library)**
   - Manages the system floating window via `WindowManager` (`TYPE_APPLICATION_OVERLAY`).
   - Bridges Jetpack Compose inside a `Service` using a dedicated `LifecycleOwner`, `SavedStateRegistryOwner`, and `ViewModelStoreOwner`.
   - Computes safe placement using `DisplayCutout` insets + user calibration offsets + drag bounds.
   - Manages dynamic `WindowManager.LayoutParams` flag transitions (`FLAG_NOT_FOCUSABLE` for pass-through vs. focusable IM mode only during inline text input).
   - Handles orientation/configuration changes and fullscreen/immersive auto-hide signals.
5. **`:core:activity` (Pure Kotlin / Coroutines)**
   - Pure state machine (`ActivityRegistry` / `ActivityCoordinator`) backed by `StateFlow` and `Mutex`.
   - Resolves multiple simultaneous live activities into primary + secondary (split pill) + background queue.
   - Enforces priority preemption, cooldowns, auto-collapse timers, and process-death state restoration hooks.
6. **`:core:events` (Android Library)**
   - Event adapters translating Android OS callbacks into normalized `ActivityEvent` emissions:
     - `NotificationListenerService` adapter (P1)
     - `MediaSessionManager` / `MediaController` monitor (P1)
     - Battery / charging `BroadcastReceiver` & `BatteryManager` monitor (P1)
     - Timer / stopwatch & system alarm observers (P1)
     - `TelecomManager` / `TelephonyCallback` call monitor (P2)
     - Download & delivery notification parsers (P2)
   - Each monitor is independently toggleable and degrades gracefully when a permission is absent or an OEM restricts an API.
7. **`:core:data` (Android Library)**
   - **DataStore Preferences** for island size, offsets, theme, gesture bindings, animation profile, and per-app notification rules.
   - **Room** (deferred to P2+ only if persistent structured data such as notification history or custom rules requires relational queries).
8. **`:app` (Android Application)**
   - Hilt `@HiltAndroidApp` root, `OverlayForegroundService`, onboarding flow, permission health dashboard, interactive cutout calibrator, and settings UI.

---

## 2. Module Dependency Graph

Dependencies are strictly acyclic (`app` → `feature` → `core/*` → `:core:model`). Pure-Kotlin modules (`:core:model`, `:core:activity`) stay fast to compile and test on the JVM.

```mermaid
flowchart TD
    APP[":app (Service, Onboarding, Settings, DI Root)"]
    ACT[":core:activity (Pure Kotlin State Engine)"]
    EVT[":core:events (OS Monitors & Adapters)"]
    OVL[":core:overlay (WindowManager & Compose Lifecycle)"]
    ANIM[":core:animation (Spring Specs & Morphing)"]
    DS[":core:designsystem (Tokens, Theme, Components)"]
    DATA[":core:data (DataStore & Repositories)"]
    MOD[":core:model (Pure Kotlin Domain Models)"]

    APP --> ACT
    APP --> EVT
    APP --> OVL
    APP --> ANIM
    APP --> DS
    APP --> DATA
    APP --> MOD

    OVL --> ANIM
    OVL --> DS
    OVL --> MOD

    EVT --> MOD
    ACT --> MOD
    DATA --> MOD
    ANIM --> DS
```

---

## 3. Event Flow & Unidirectional Data Flow

```mermaid
sequenceDiagram
    participant OS as Android OS / Apps
    participant Mon as Event Monitor (:core:events)
    participant Mgr as Activity Manager (:core:activity)
    participant Ovl as Overlay Engine (:core:overlay)
    participant UI as Island Compose UI

    OS->>Mon: MediaSession / Notification / Battery Intent
    Mon->>Mon: Normalize & filter (per-app rules, privacy)
    Mon->>Mgr: dispatch(ActivityEvent.Upsert / Remove)
    Mgr->>Mgr: Resolve priority, dual-slot & auto-collapse TTL
    Mgr-->>Ovl: StateFlow<IslandUiState>
    Ovl->>Ovl: Update WindowManager bounds / visibility
    Ovl->>UI: Recompose with Animation Engine spring state
    UI->>Ovl: User Gesture (Tap, Long-Press, Swipe, Drag)
    Ovl->>Mgr: dispatch(IslandIntent.Expand / Collapse / Dismiss / Action)
```

---

## 4. Overlay Engine Architecture

### Window Strategy `[Proposed — Pending PO Confirmation]`

- **Primary Mechanism:** `WindowManager` using `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY` hosted inside a dedicated `OverlayForegroundService` (`foregroundServiceType="specialUse"` on Android 14+ / API 34+).
- **Why not `AccessibilityService` as primary?**
  1. Strongest privacy alignment: BeeByte does not inspect arbitrary screen contents.
  2. Avoids Android 13+ "Restricted Settings" sideloading friction and Play Protect false positives triggered by Accessibility overlays.
  3. Clean separation: if an optional gesture (e.g., global screenshot/lock) is ever desired in P3/P4, Accessibility can be an _opt-in_ capability rather than a hard requirement.

### Compose-in-Service Lifecycle Bridge

- An Android `Service` does not implement `LifecycleOwner` or `SavedStateRegistryOwner` by default.
- `:core:overlay` provides `OverlayLifecycleOwner` (`LifecycleOwner` + `SavedStateRegistryOwner` + `ViewModelStoreOwner`) attached to the `ComposeView` before `windowManager.addView(...)` and cleanly torn down (`ON_PAUSE` → `ON_STOP` → `ON_DESTROY`, `viewModelStore.clear()`) on service stop or permission revocation.

### Touch, Drag & Focus Handling

- **Default State:** `FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS` (allowing status-bar-level placement while letting all touches outside the pill pass straight to the underlying app).
- **Drag Mode (P0):** Long-press or explicit calibration drag updates `WindowManager.LayoutParams.x` / `y` smoothly, clamped within safe screen bounds, and persists normalized offsets to DataStore.
- **Inline Input Mode (P1+):** When an expanded card opens a reply input field, `OverlayWindowController` temporarily clears `FLAG_NOT_FOCUSABLE` and sets `FLAG_ALT_FOCUSABLE_IM` (while pausing auto-collapse), then restores `FLAG_NOT_FOCUSABLE` immediately on blur/dismiss.

### Display Cutout & Rotation Awareness

- Reads `WindowMetrics` + `DisplayCutout` bounding rects to locate center, left, or right punch-holes automatically.
- Stores **separate orientation-aware profiles** (portrait vs. landscape) so the island can reposition or auto-hide cleanly during fullscreen landscape video/gaming.

---

## 5. Activity State Management

### Activity Contract

Every live activity implements a uniform domain model in `:core:model`:

- `id: ActivityId` (stable composite key, e.g., `media:com.spotify.music`)
- `source: ActivitySource` (`MEDIA`, `CALL`, `TIMER`, `CHARGING`, `NOTIFICATION`, `DOWNLOAD`, `NAVIGATION`, `PLUGIN`)
- `priority: ActivityPriority` (`CRITICAL` > `HIGH` > `NORMAL` > `LOW` > `AMBIENT`)
- `compactPayload`, `expandedPayload`, `actions`
- `updatedAtEpochMs`, `expiresAtEpochMs` (optional TTL for transient alerts like charging connected)

### Priority & Multi-Activity Rules

1. **Tiered Preemption:** `CRITICAL` (incoming call) preempts `HIGH` (active navigation/timer) > `NORMAL` (media playback, downloads) > `LOW` (transient notification preview) > `AMBIENT` (idle widget).
2. **Simultaneous Slots (P2):** Up to 2 concurrent activities can render in **Dual Split** mode (primary pill + compact secondary badge), while additional lower-priority activities remain in an ordered **Activity Queue** reachable by horizontal swipe.
3. **Transient Restoration:** When a transient high-priority alert (e.g., 5-second notification preview or charging pulse) expires, the engine automatically restores the previous ongoing activity (e.g., music playback or active timer).

---

## 6. Permissions & Graceful Degradation

| Permission / Capability                        | When Needed      | Purpose                                          | Fallback if Denied / Restricted                                          |
| :--------------------------------------------- | :--------------- | :----------------------------------------------- | :----------------------------------------------------------------------- |
| `SYSTEM_ALERT_WINDOW`                          | **P0**           | Draw floating island over apps                   | Onboarding gate + clear status card; app runs settings-only              |
| `POST_NOTIFICATIONS` (API 33+)                 | **P0**           | Persistent Foreground Service notification       | Service still functions on pre-33; onboarding prompts user on 33+        |
| `FOREGROUND_SERVICE` + `SPECIAL_USE` (API 34+) | **P0**           | Keep overlay service alive reliably              | OS-enforced manifest requirement                                         |
| `BIND_NOTIFICATION_LISTENER_SERVICE`           | **P1**           | Notifications, media metadata, timers, downloads | Media/notification modules disabled; charging & local preview still work |
| `READ_PHONE_STATE` / Call Screening (optional) | **P2**           | Incoming/ongoing call state                      | Falls back to call notifications via `NotificationListenerService`       |
| `INTERNET`                                     | **Never (Core)** | **Not requested** — 100% on-device privacy       | N/A                                                                      |

### OEM Background Survival Strategy

Samsung One UI, Xiaomi HyperOS/MIUI, OPPO/realme ColorOS, vivo FuntouchOS, HONOR MagicOS, and TECNO/Infinix HiOS/XOS impose vendor-specific autostart and battery restrictions. BeeByte will include:

- A non-intrusive **System Health Check** screen detecting `PowerManager.isIgnoringBatteryOptimizations()`.
- Deep-links to vendor-specific battery/autostart settings where supported, with clear human-readable instructions when OEMs do not expose a direct intent.

---

## 7. Architecture Decisions Status

1. **License:** **Apache License 2.0** `[Confirmed]`
2. **Overlay Mechanism:** **`SYSTEM_ALERT_WINDOW` + `OverlayForegroundService` (`specialUse`)** as primary, with no `AccessibilityService` required `[Confirmed]`
3. **SDK Baseline:**
   - **`minSdk = 34` (Android 14)** `[Confirmed]` — gives clean `WindowMetrics`/`DisplayCutout`, `FOREGROUND_SERVICE_SPECIAL_USE`, and zero legacy pre-14 workarounds.
   - `compileSdk = 37` / `targetSdk = 36` (verified against AGP 9.x + Compose BOM `2026.11.01`).
4. **Application ID & Multi-Module Layout:** `com.BeeByte.app` with modular structure (`:app` + `:core:*`) `[Confirmed]`.
