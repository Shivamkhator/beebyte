# BeeByte

**Your Android. More Alive.**

BeeByte is an open-source, privacy-first, customizable Dynamic Island / Live Activity experience for Android (Android 14+).

> **Project Status:** Active Early Development — currently implementing **Milestone 1 (Foundation & Core Overlay)**.

---

## Download

- **[Download app-release.apk](release/app-release.apk)** (Android 14+, 2.68 MB)

### Quick Install on Phone
1. Tap **Download** (or download the raw APK) and open `app-release.apk` on your phone.
2. Allow **"Install unknown apps"** when prompted.
3. If Android shows *"Restricted setting"* when enabling **Accessibility** or **Notification access**, open **Settings → Apps → BeeByte → `⋮` → Allow restricted settings**, then enable the permissions inside the app.

---

## Core Principles

- **Privacy-First:** Runs 100% locally on-device with **zero `INTERNET` permission** in core builds and **no `AccessibilityService` required** for overlays.
- **Modular & Contributor-Friendly:** Clean separation between pure-Kotlin state management (`:core:activity`, `:core:model`), Android event monitors (`:core:events`), `WindowManager` overlay lifecycle (`:core:overlay`), and spring animations (`:core:animation`).
- **Universal Android Experience:** Built with `DisplayCutout` calibration, orientation profiles, and OEM battery-survival diagnostics.

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **DI:** Hilt
- **Concurrency:** Kotlin Coroutines & `StateFlow`
- **Persistence:** Jetpack DataStore Preferences
- **Build:** Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`)
- **Minimum SDK:** Android 14 (API 34)

## Documentation

- [Technical Architecture](docs/architecture.md)
- [Development Roadmap](docs/roadmap.md)
- [Development Setup](docs/development.md)
- [Competitor Analysis](docs/competitor-comparison.md)
- [Design System](docs/design-system.md)
- [Contributing Guide](CONTRIBUTING.md)
- [Security Policy](SECURITY.md)

## License

BeeByte is licensed under the [Apache License 2.0](LICENSE).
