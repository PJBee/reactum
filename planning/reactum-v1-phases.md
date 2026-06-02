# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Reactum v1 — Phased Implementation Plan

## Context

Source design: [reactum-brainstorm-v1.md](reactum-brainstorm-v1.md). That doc is authoritative; this doc decomposes it into phases of atomic, stateless steps a local LLM can execute one at a time.

**Atomic = one file (or one tightly-scoped pair) per step.** Each step lists: target path, responsibility, key types/APIs to use, dependencies (already created in a prior step), and a one-line acceptance check. The brainstorm doc is the shared context the executor reads alongside any single step.

A research phase comes first so coding decisions are grounded in current Android / Compose / Material 3 / IME guidance, not stale training data. Each research step emits a short notes file under `planning/research/` that later steps cite by path.

Phases run in order. Within a phase, steps may parallelize unless a dependency is named. After each phase, run `./gradlew :app:assembleDebug` to catch breakage before advancing.

---

## Phases (detailed checklists in `phases/`)

Each phase is a self-contained checklist with `[ ]` checkboxes. Open the corresponding file for the full step descriptions.

| # | File | Phase |
|---|------|-------|
| 0 | [phases/00-research.md](phases/00-research.md) | Research modern Android app design & best practices |
| 1 | [phases/01-repo-tooling.md](phases/01-repo-tooling.md) | Repo & tooling |
| 2 | [phases/02-module-skeletons.md](phases/02-module-skeletons.md) | Module skeletons |
| 3 | [phases/03-source-api-contract.md](phases/03-source-api-contract.md) | Source API contract |
| 4 | [phases/04-data-layer.md](phases/04-data-layer.md) | Data layer (`lib/data`) |
| 5 | [phases/05-local-source.md](phases/05-local-source.md) | Local source provider (`source/local`) |
| 6 | [phases/06-compose-primitives.md](phases/06-compose-primitives.md) | Shared Compose primitives (`lib/compose`) |
| 7 | [phases/07-companion-app-shell.md](phases/07-companion-app-shell.md) | Companion app shell |
| 8 | [phases/08-companion-app-screens.md](phases/08-companion-app-screens.md) | Companion app screens |
| 9 | [phases/09-ime-service.md](phases/09-ime-service.md) | IME service |
| 10 | [phases/10-verification.md](phases/10-verification.md) | Verification & polish |

## Critical files index

(Executor reference; full descriptions in the brainstorm doc.)

- Build: `gradle/libs.versions.toml`, `settings.gradle.kts`, root + per-module `build.gradle.kts`.
- App config: `AndroidManifest.xml`, `res/xml/method.xml`, `res/xml/file_paths.xml`, `res/values/{strings,themes}.xml`.
- `lib/compose/`: `Theme.kt`, `AppAsyncImage.kt`, `ImageGridList.kt`, `TagChipRow.kt`, `ViewModeToggleIcon.kt`, `LifecycleInputMethodService.kt`, `ImeComposeRoot.kt`.
- `lib/data/`: `AppDatabase.kt`, `Image.kt`, `Tag.kt`, `ImageTagCrossRef.kt`, `ImageWithTags.kt`, `ImageDao.kt`, `TagDao.kt`, `ImageRepository.kt`, `ImageFileStore.kt`, `AppPrefs.kt`.
- `source/api/`: `ImageSource.kt`, `SourceImage.kt`, `SourceResult.kt`, `Capability.kt`, `ImageSourceRegistry.kt`.
- `source/local/`: `LocalLibrarySource.kt`.
- App ui: `ReactumApplication.kt`, `MainActivity.kt`, `Routes.kt`, `AppNavHost.kt`, `ui/library/`, `ui/import/`, `ui/detail/`, `ui/tags/`, `ui/settings/`.
- App ime: `ReactumImeService.kt`, `ImeRootView.kt`, `PickerScreen.kt`, `BackspaceButton.kt`, `EditorInstance.kt`, `InputFeedbackController.kt`.
- Research: `planning/research/*.md`.

---

## Notes for the executing LLM

- One step per turn. Do not batch.
- Read [reactum-brainstorm-v1.md](reactum-brainstorm-v1.md) for any ambiguity.
- Cite the relevant `planning/research/*.md` file when a step's choices depend on it (versions, APIs, gotchas).
- After each phase, run `./gradlew :app:assembleDebug` and fix compile errors before advancing.
- If a step needs a type/file from a later step, that's a phase ordering bug — flag it.
- `source/api` must NOT depend on Compose, Room, or any sibling module. If a step makes you violate that, stop.
