# AGENTS.md — Reactum

> **Purpose:** This file documents the conventions, workflows, and expectations for all contributors working on the Reactum project — including human developers, AI coding agents, and CI/CD pipelines.

---

## 1. Project Overview

### 1.1 What is Reactum?

Reactum consists of two distinct components:

1. **The App** — A standalone application for managing and organizing an image library. Users can add images, create collections, and apply tags to categorize their content.

2. **The Input Method Editor (IME)** — A keyboard extension that reads from the app's image library, allowing users to browse and insert images into any text input field across the device.

The two components share a common data layer but serve different purposes: the app is for content creation and management, while the IME is for content consumption and insertion. The architecture uses a modular design with a clean separation between UI, data, and source layers.

### 1.2 Architecture

```
reactum/
├── app/                            # Application module
│   ├── ReactumApplication.kt       # App class; Koin DI setup
│   ├── Routes.kt
│   ├── navigation/                 # AppNavHost
│   └── ui/
│       ├── MainActivity.kt
│       ├── screens/                # LibraryScreen, TagsScreen, ImportScreen, …
│       ├── library/                # LibraryViewModel
│       ├── tags/                   # TagViewModel
│       ├── import/                 # ImportViewModel, ImportCard
│       └── mapping/                # UiMappers (data entity → UI model)
├── lib/
│   ├── compose/                    # Shared Compose UI + IME infrastructure
│   │   ├── ime/                    # LifecycleInputMethodService, ImeComposeRoot
│   │   │                           # (NOT a separate Gradle module)
│   │   ├── model/                  # TagUiModel, ImageUiModel
│   │   ├── theme/
│   │   ├── grid/
│   │   ├── image/
│   │   ├── selection/
│   │   ├── tags/
│   │   └── icons/
│   └── data/                       # Repository, DAO, database, preferences
│       ├── repository/             # (source under java/, not kotlin/)
│       ├── dao/
│       ├── db/
│       ├── entity/
│       ├── store/
│       └── prefs/
└── source/
    ├── api/                        # Interfaces, domain types, enums
    │                               # ImageSource, SourceImage, ImageBrowser,
    │                               # ThemeMode, ViewMode, Capability, …
    └── local/                      # LocalLibrarySource
```



### 1.3 Tech Stack

| Category | Technology |
|---|---|
| Language | Kotlin |
| UI Framework | Jetpack Compose (Material 3 Expressive) |
| Build System | Gradle (Kotlin DSL) with Version Catalog |
| DI | Koin |
| Database | Room |
| Async | Kotlin Coroutines + Flow |
| Serialization | Kotlinx Serialization |
| Image Loading | Coil |
| Navigation | Jetpack Navigation Compose |

---

## 2. Getting Started

### 2.1 Prerequisites

- Android Studio Hedgehog (latest stable) or later
- JDK 17 or later
- Android SDK API 37 (target) with API 28 (minimum)
- Gradle 8.9+

### 2.2 Clone and Build

```bash
git clone <repository-url>
cd <project-directory>
./gradlew :app:assembleDebug
```

### 2.3 Run Tests

```bash
# Unit tests
./gradlew :app:testDebugUnitTest

# Instrumented tests (requires connected device)
./gradlew :app:connectedDebugAndroidTest
```

---

## 3. Development Workflow

### 3.1 Branching Strategy

```
main ──────────────────────────────
  ├── feat/<issue-number>-<short-description>
  ├── fix/<issue-number>-<short-description>
  └── refactor/<short-description>
```

- All work happens on feature branches. Never commit directly to `main`.
- Branch names follow the pattern: `<type>/<ticket-or-issue>-<kebab-case-description>`.
- Types: `feat`, `fix`, `refactor`, `docs`, `chore`, `test`.

---

## 4. Code Style and Conventions

### 4.1 Kotlin Style

- Use Kotlin idioms: prefer `val` over `var`, use smart casts, leverage standard library functions.
- Follow the [official Kotlin style guide](https://kotlinlang.org/docs/coding-conventions.html).
- Max line length: 120 characters.
- Use `kotlin.code.style=official` in `gradle.properties`.

### 4.2 Compose Conventions

- Use **Material 3 Expressive** components (`MaterialExpressTheme`, `expressiveLightColorScheme`, etc.).
- All composables should be `@Composable` and follow single-responsibility.
- Extract reusable UI logic into custom composables — avoid large inline lambda blocks.
- Use `remember` and `derivedStateOf` for performance optimization.
- Theme colors, typography, and spacing must come from the current `MaterialTheme`, not hardcoded values.

### 4.3 Architecture Patterns

- **MVVM:** ViewModels manage UI state; Views observe state via `StateFlow`.
- **Repository Pattern:** Data access is abstracted behind repository interfaces.
- **Dependency Injection:** Inject dependencies — never instantiate them inside ViewModels or composables.
- **Clean separation:** `app/` depends on all modules but owns the mapping between data entities and UI models. `lib/compose/` depends only on `source:api` (interfaces and domain types) — it has zero direct `lib:data` dependencies. `lib:data` has zero UI dependencies.

### 4.4 Naming Conventions

| Element | Convention | Example |
|---|---|---|
| Classes | `PascalCase` | `ImageRepository` |
| Functions / Properties | `camelCase` | `loadImages()`, `selectedImage` |
| Constants | `SCREAMING_SNAKE_CASE` | `MAX_IMAGE_SIZE` |
| Composables | `PascalCase` | `ImageGrid()`, `TagChipRow()` |
| ViewModels | `PascalCase` + `ViewModel` suffix | `LibraryViewModel` |
| Test classes | `PascalCase` + `Test` suffix | `ImageRepositoryTest` |


### 4.5 Error Handling

- Use sealed classes or sealed interfaces for error types.
- Never swallow exceptions — log or surface them.
- Use `Result<T>` for functions that can fail and the caller should handle it.
- Display user-facing errors in the UI layer, not in domain/data layers.


---

## 5. Testing

### 5.1 Test Structure

```
app/src/test/          # Unit tests (JUnit, Kotlin)
app/src/androidTest/   # Instrumented tests (Espresso, Compose Test)
lib/data/src/test/     # Data layer unit tests
```

### 5.2 Test Requirements

- **Every new feature** must include at least one test covering its core behavior.
- **Bug fixes** must include a regression test.
- Aim for **critical path coverage** — login, navigation, data persistence, and error states.
- Unit tests must run without an Android device (use Robolectric or pure JUnit).

### 5.3 Test Frameworks

| Layer | Framework |
|---|---|
| Unit tests | JUnit 4/5, Kotlin Test |
| Mocking | MockK |
| Compose UI | Compose Test Rule |
| Integration | Hilt Android Testing |


---

## 6. CI / CD

### 6.1 Pipeline Stages

1. **Lint** — `./gradlew lintDebug`
2. **Build** — `./gradlew :app:assembleDebug`
3. **Unit Tests** — `./gradlew :app:testDebugUnitTest`
4. **Instrumented Tests** — `./gradlew :app:connectedDebugAndroidTest` (device required)

### 6.2 Quality Gates

- All stages must pass before merge.
- No new lint errors or warnings.
- No compilation warnings.
- Test coverage must not decrease on a PR basis.


---

## 7. Release Process

### 7.1 Versioning

Follow [Semantic Versioning](https://semver.org/): `MAJOR.MINOR.PATCH`.

- **MAJOR:** Breaking API or behavior changes.
- **MINOR:** New features, backward-compatible.
- **PATCH:** Bug fixes, backward-compatible.

### 7.2 Release Checklist

- [ ] All PRs for this release are merged to `main`.
- [ ] Changelog is updated.
- [ ] Version code and name are bumped in `gradle.properties` or version catalog.
- [ ] Internal test track is populated.
- [ ] Release build is generated and signed.


---

## 8. Security

- **Never commit secrets, API keys, or credentials.** Use `local.properties` or environment variables for sensitive values.
- `.gitignore` must block `*.jks`, `*.keystore`, `local.properties`, and any file containing secrets.
- Use ProGuard/R8 rules in `proguard-rules.pro` to obfuscate release builds.
- Audit dependencies regularly for known vulnerabilities.


---

## 9. Maintenance

### 9.1 Dependency Updates

- Review `gradle/libs.versions.toml` (Version Catalog) monthly.
- Update AGP, Kotlin, and Compose together to avoid version conflicts.
- Test thoroughly after any dependency update — run full CI pipeline.

### 9.2 Technical Debt

- Tag technical debt with `TODO(<author>): <description>` or `FIXME(<author>): <description>` comments.
- Track larger debt items as issues in the project tracker.
- Address debt during dedicated refactoring sprints or alongside related feature work.

### 9.3 Documentation

- Update this file when workflows, conventions, or architecture change.
- Document public APIs with KDoc comments.
- Keep `README.md` aligned with this file's getting-started section.

---

## 10. AI Agent Guidelines

This project is designed to be workable by AI coding agents. The following conventions enable this:

### 10.1 Serena Integration

- Use Serena for symbol-level operations (rename, find references, search).
- Always load the Serena project before making changes.
- Use `serena_get_symbols_overview` to understand new files before editing.

### 10.2 TDD Workflow

- Write the failing test **before** writing implementation.
- Run `./gradlew :app:testDebugUnitTest` after each change to verify.
- Follow red-green-refactor cycle strictly.

### 10.3 Build Verification

- After every code change, run `./gradlew :app:assembleDebug 2>&1 | grep -E "(warning|error|BUILD)" --color=never`.
- Fix all warnings and errors before considering a change complete.

### 10.4 File Operations

- Use the provided file tools (read, edit, write, glob, grep) for all file operations.
- Never use shell commands for file manipulation when a dedicated tool exists.

### 10.5 Context Loading

- Always read the Kilo configuration files (`.kilo/command/*.md`, `.kilo/agent/*.md`, `kilo.json`) for project-specific agent instructions.
- Check `.kilo/rules/` for domain-specific rules (e.g., `json.md`, `translate.md`).

### 10.6 Research Before Guessing

- Never guess when you encounter an error or uncertainty. Use web search tools (webfetch, context7, grep) to find accurate information.
- If you are unsure how to use a library, API, or framework feature, look up the official documentation before proceeding.
- When investigating bugs or unexpected behavior, search the codebase and relevant documentation to understand the root cause rather than applying speculative fixes.
- Prioritize verified solutions from official sources over assumptions based on general knowledge.


---

## Appendix A: Quick Reference

| Action | Command |
|---|---|
| Build debug APK | `./gradlew :app:assembleDebug` |
| Run unit tests | `./gradlew :app:testDebugUnitTest` |
| Run instrumented tests | `./gradlew :app:connectedDebugAndroidTest` |
| Run lint | `./gradlew lintDebug` |
| Clean build | `./gradlew clean` |

## Appendix B: Module Dependency Graph

```
app          → lib:compose, lib:data, source:api, source:local
lib:compose  → source:api
lib:data     → source:api
source:local → source:api, lib:data
source:api   → (interfaces/types only)
```


## Appendix C: Launcher Icon Generation

The launcher icon is generated from [`reactum-logo.svg`](reactum-logo.svg) (512×512 viewBox). The output is an [adaptive icon](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive): a transparent foreground PNG layered over a solid background drawable, with the launcher applying its own mask (circle, squircle, etc.).

### Authoring rules for `reactum-logo.svg`

- **Keep all artwork inside the 512×512 viewBox** — strokes and shapes that extend past the edge will be clipped at raster time.
- **No outer border / shape** — the logo should be shape-agnostic so it composes with any launcher mask. Let the background gradient fade to the background drawable color at the edges instead of drawing a circle stroke.
- **Outer color must match the background drawable.** The background is [`app/src/main/res/drawable/ic_launcher_background.xml`](app/src/main/res/drawable/ic_launcher_background.xml) (solid `#D98A7A`). The radial gradient's outer stop is `#D98A7A` so the foreground edges blend seamlessly into the background.

### Output layout

- **Foreground** (`mipmap-<bucket>/ic_launcher_foreground.png`) — 108dp adaptive layer. Sizes: mdpi 108, hdpi 162, xhdpi 216, xxhdpi 324, xxxhdpi 432 px.
- **Foreground is padded to fit the 66dp safe zone.** The SVG is rendered to the inner size (66/108 of the foreground) and centered on a transparent canvas at the full 108dp size. This keeps artwork inside the safe zone so no launcher mask clips it; the background drawable fills the outer ring in matching `#D98A7A`.
- **Round (legacy)** (`mipmap-<bucket>/ic_launcher_round.png`) — full-bleed at standard launcher sizes: mdpi 48, hdpi 72, xhdpi 96, xxhdpi 144, xxxhdpi 192 px.
- **Adaptive icon XML** lives at [`app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`](app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml) and references `@drawable/ic_launcher_background` + `@mipmap/ic_launcher_foreground`.

### Regenerate command

Requires `rsvg-convert` and `magick` (ImageMagick) on `PATH`.

```bash
set -e
# Adaptive foreground: render to inner safe-zone size, then pad with transparency to full 108dp
for entry in "mdpi:108:66" "hdpi:162:99" "xhdpi:216:132" "xxhdpi:324:198" "xxxhdpi:432:264"; do
  bucket="${entry%%:*}"; rest="${entry#*:}"; fg="${rest%%:*}"; inner="${rest##*:}"
  out="app/src/main/res/mipmap-${bucket}/ic_launcher_foreground.png"
  rsvg-convert -w "$inner" -h "$inner" reactum-logo.svg -o /tmp/_fg.png
  magick /tmp/_fg.png -background none -gravity center -extent "${fg}x${fg}" "$out"
done

# Legacy round: full-bleed at standard sizes
for entry in "mdpi:48" "hdpi:72" "xhdpi:96" "xxhdpi:144" "xxxhdpi:192"; do
  bucket="${entry%%:*}"; size="${entry##*:}"
  out="app/src/main/res/mipmap-${bucket}/ic_launcher_round.png"
  rsvg-convert -w "$size" -h "$size" reactum-logo.svg -o "$out"
done
rm -f /tmp/_fg.png
```

After regenerating, reinstall the app — the launcher caches icons and won't pick up changes from a hot reload.

### Common pitfalls

- **Rendering the foreground full-bleed at 108dp** — artwork that reaches the SVG edge gets clipped by the launcher mask. Always pad to the safe zone.
- **Sizing PNGs as legacy 48dp icons** (mdpi 48, hdpi 72, …) for the *adaptive* foreground — adaptive foregrounds are 108dp; legacy 48dp sizes only apply to `ic_launcher_round.png`.
- **Drawing a circle stroke at the SVG edge** — it either gets half-clipped by the viewBox or pigeonholes the logo into one launcher shape. Prefer a shape-agnostic gradient that matches the background drawable color at the edges.

---

## Appendix D: Key Files

| File | Purpose |
|---|---|
| `build.gradle.kts` (root) | Root build configuration, plugin versions |
| `settings.gradle.kts` | Module inclusion, repository configuration |
| `gradle/libs.versions.toml` | Version catalog — all dependency versions |
| `gradle.properties` | Gradle properties, SDK versions |
| `app/src/main/AndroidManifest.xml` | App manifest, permissions, activities |
| `app/src/main/kotlin/app/pjb/reactum/ReactumApplication.kt` | Application class, DI setup |
| `app/src/main/kotlin/app/pjb/reactum/navigation/AppNavHost.kt` | Navigation graph |
