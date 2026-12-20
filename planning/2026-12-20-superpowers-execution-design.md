# Reactum — Execution Redesign (Superpowers Process) — Design

Date: 2026-12-20 · Status: draft (builder check + partner approval pending)
Binding spec: `planning/implementation-plan.md` (§1–§14, all decisions user-confirmed via grilling sessions). This doc adds the process delta and the rulings below; it does not re-open product design.

## Intent & Why

Execute the Reactum build — Phases 1–6 — through the superpowers process: brainstorming → design doc → `writing-plans` (task-formatted plan with per-task briefs) → strict TDD execution (`executing-plans`: isolated branch, ledger, RED-GREEN per step, fresh-context final review). The earlier Phase 1 scaffold was implemented outside this process and reverted (`e1d47eb`); product design is unchanged.

## Scope

- All phases: 1 (scaffold, redone) through 6 (polish), per plan §12 exit criteria.
- AGENTS.md user-mandated rules: superpowers mandate restored (`44433d7`); adb install-and-launch rule lands with the scaffold commit (tracker rule: build commands join the scaffolding commit).

## Goals / Non-goals

Goals: each phase's §12 exit criteria verifiably met at its boundary; `:core` pure JVM; signature-permission wiring provable in built APKs; `./gradlew build` green at every commit; device smoke tests on the connected emulator.
Non-goals: no product-design changes; no reopening grilled decisions; no network features (Ktor excluded from v1); never copy Morphe source (stack only — plan §13 licensing note).

## Constraints (environment facts learned building Phase 1 once)

- AGP 9.5.3 ships built-in Kotlin: never apply `org.jetbrains.kotlin.android`; Compose requires the external `org.jetbrains.kotlin.plugin.compose` plugin, pinned to the Kotlin version.
- Kotlin 2.4.21 has no JDK 27 target → `jvmToolchain(17)` in every module (host default JDK is 27).
- Compose BOM 2026.12.00 (ui 1.13.1) requires compileSdk ≥ 37.1 → `compileSdk = 37` + `compileSdkMinor = 1`; SDK platform `android-37.1` installed. targetSdk 37, minSdk 31, Gradle wrapper 9.9.4.
- `:app` and `:keyboard` must share one signing key (plan §4, risk R5).

## Approaches

- **Chosen**: `writing-plans` task-formatted plan over the existing spec, executed inline (`executing-plans`) with TDD. Phases are tightly coupled (3 consumes 2's DB, 5 consumes 4's provider), so `subagent-driven-development`'s mostly-independent precondition fails; the final whole-branch review still goes to a fresh reviewer subagent.
- **Rejected**: per-task subagent dispatch (coupling + shared contracts); direct spec→code without a task plan (the process gap that caused the redo).

## Rulings (my calls — correctable)

1. **Provider authority**: keep `com.reactum.library` — the §4 placeholder is finalized now; renaming later churns manifest + keyboard client for no gain.
2. **Signing fallback**: release signing reads gitignored `keystore.properties`; when absent, fall back to the shared debug key so clean checkouts build. Cost if wrong: a release accidentally shipped debug-signed — mitigated by §4 release notes + CI single-key requirement.
3. **Environment facts** (AGP 9 built-in Kotlin, toolchain 17, compileSdk 37.1) are absorbed into plan §13 and module configs; the plan's pins stay otherwise unchanged.
4. **Doc layout**: the new task-formatted plan is a separate file (placement per `writing-plans`); `planning/implementation-plan.md` remains the binding spec/source of truth. This design doc goes in `planning/` (repo convention reserves `docs/` for usage docs).

## Builder check — answers & calls (2026-12-20)

Reviewer questions; all resolved without partner input:

1. **Phase 1 signing gate** = static evidence: permission declared in `:app` manifest, used in `:keyboard` manifest, both APKs share one signing certificate (`apksigner verify`). Runtime grant resolution is Phase 4 — the provider must exist before "resolvable" can mean anything dynamic.
2. **Phase 3 preview data path**: `LocalLibrarySource` backed in-process by the Room DAO (`:app` hosts the UI and will host the provider); the provider becomes the external client surface in Phase 4 and `:keyboard`'s path in Phase 5. "Same source path" = same `ImageSource` implementation, not necessarily a cross-process call. Cost if wrong: preview skips exercising the provider in Phase 3 — Phase 4 contract tests + Phase 5 smoke cover it.
3. **`:keyboard` is a `com.android.application` module** — an IME ships as an installable APK (`method.xml`, `InputMethodService`); `:core`/`:picker-ui` are libraries.
4. **Signing fallback** = each machine's default debug keystore: one machine builds both modules with one key, so local dev + emulator satisfies the signature permission. Release without `keystore.properties` is not a shippable artifact (documented). Cross-machine dev installs would fail the permission — accepted for solo single-machine development.
5. **One plan covers Phases 1–6** — that is this process; Phase 1 gets no separate cycle. TDD exemption applies only to pure build-config tasks, per the TDD skill's exception list.
6. **Phase 4 probe** = `:keyboard` instrumentation test querying provider metadata (no new module in the DAG); **denial evidence** = `adb shell content query` from the shell uid, which holds no signature permission.
7. **Automated vs manual**: exit criteria are automated wherever §11 names a test kind (JUnit / instrumented / Compose UI); purely experiential criteria (cold-start measurement, prompt & theming UX) are manual emulator-5554 checks with evidence (logs, screenshots) recorded in the ledger.

## Left to the builder

Task decomposition and briefs (`writing-plans`); TDD ordering within phases; exact test implementations per §11; device smoke tests (emulator-5554); ledger + review per `executing-plans`.