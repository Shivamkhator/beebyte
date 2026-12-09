# Contributing to BeeByte

Thank you for helping make **BeeByte** better!

## Clean-Room & Licensing Policy

BeeByte is licensed under the **Apache License 2.0**.

- **Do not copy source code, layouts, or assets** from GPLv3 projects or repositories without an explicit compatible license.
- All contributions must be your original work (or properly licensed under an Apache-2.0-compatible permissive license with full attribution).
- By submitting a pull request, you agree your contributions are licensed under the Apache License 2.0.

## Architecture Boundaries

Please respect module boundaries documented in [docs/architecture.md](docs/architecture.md):

- `:core:model` and `:core:activity` are **pure Kotlin** (no `android.*` imports).
- `:core:overlay` handles `WindowManager` and Compose-in-Service lifecycles, not activity business logic.
- `:core:events` normalizes Android OS events without directly mutating UI views.

## Development Workflow

1. Fork the repository and create a branch from `main` (`feat/<topic>` or `fix/<topic>`).
2. Keep changes focused and incremental.
3. Add or update unit tests (and Compose UI tests where applicable).
4. Run verification before opening a PR:
   ```powershell
   .\gradlew.bat test testDebugUnitTest lintDebug assembleDebug
   ```
5. Fill out the Pull Request template, noting which physical device / Android version you tested on.

## Code Style

- Follow standard Kotlin coding conventions (`ktlint` / Android Studio Kotlin style).
- Write small, single-purpose functions with concise KDoc on public APIs.
- Never commit signing keys, `local.properties`, or personal tokens.
