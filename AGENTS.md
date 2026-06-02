# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# AGENTS.md — Reactum

## Stack
Kotlin, Jetpack Compose (Material 3 Expressive), Koin, Room, Coroutines/Flow, Coil, Kotlinx Serialization.

## Module rules (never violate)
- `lib:compose` → `source:api` only. Zero `lib:data` dependencies.
- `lib:data` → zero UI dependencies.
- `app` owns all mappings between data entities and UI models.

## Code conventions
- Prefer `val` over `var`. Max line length 120. Follow official Kotlin style.
- Use Material 3 Expressive components (`@OptIn(ExperimentalMaterial3ExpressiveApi::class)`). Never hardcode colors, typography, or spacing — use `MaterialTheme`.
- MVVM: ViewModels expose `StateFlow`. Views observe, never pull.
- Inject all dependencies via Koin. Never instantiate inside ViewModels or composables.
- Sealed classes/interfaces for error types. Never swallow exceptions. Use `Result<T>` for fallible functions.

## Before writing any UI component
Check AndroidX first: [material3 API reference](https://developer.android.com/reference/kotlin/androidx/compose/material3/package-summary). If it exists in `androidx.compose.material3` (even experimental), use it. Never add a composables.com Maven coordinate — it is a docs mirror, not a library.

## Never do these
- Unzip `.jar` or `.aar` files to investigate APIs (`unzip`, `jar xf`, `aapt`, `javap`, etc.). Use the AndroidX API reference or IDE "Go to declaration" instead.
- Use shell commands for file operations when a dedicated tool exists.
- Commit secrets, API keys, or credentials. Use `local.properties` or env vars.

## Agent workflow
1. Load Serena project before making changes. Use `serena_get_symbols_overview` on unfamiliar files.
2. Write the failing test before writing implementation (TDD, red-green-refactor).
3. After every code change: `./gradlew :app:assembleDebug 2>&1 | grep -E "(warning|error|BUILD)" --color=never`. Fix all warnings and errors before continuing.
4. Never guess on errors — search the codebase and official docs before applying a fix.
5. Read `.kilo/rules/` and `.kilo/command/*.md` at session start for project-specific instructions.
6. Since this is a primarily local-LLM coded application, do not use parallel subagents. Perform all tasks sequentially.
