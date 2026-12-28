# Plan-Deferred Remediation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.
>
> Location note: saved under `planning/` per repo convention (matches `planning/2026-12-27-code-review-remediation-plan.md`), overriding the writing-plans default `docs/superpowers/plans/`.

**Goal:** Triage all 11 "Plan-deferred findings" from the 2026-12-27 code-review remediation and close or act on each: 9 rows are explicitly closed with evidence, 2 become small tasks (FOSS-release version hygiene; a reusable pre-release manual-verification checklist).

**Architecture:** No behavior changes, no module changes. One build-config edit (version) gated on a user release decision, one docs edit (checklist section). Everything else is closed as accepted-as-is, praise, stale, or already-covered-by-existing-instrument — deliberately NOT padded into tasks.

**Tech Stack:** Gradle 9.9.4 / AGP 9.5.3 (version fields in `app/build.gradle.kts`), markdown docs only otherwise.

**Spec:** `tmp/code-review-remediation-rulings-and-deferred.md` (sections "Plan-deferred findings" + "Tracked in IDEAS.md"), backed by `planning/code-review-2026-12-27.md` (test-audit §3–§4, findings L2/L5–L9/N1/N6) and the binding rulings in `planning/2026-12-27-code-review-remediation-plan.md`. All verified against `main` @ `0f03f1d`.

## Global Constraints

- `./gradlew build` (ktlint + detekt gate) green at every task boundary; fix formatting with `./gradlew ktlintFormat`, re-check `./gradlew detekt ktlintCheck` (AGENTS.md).
- Commit after every task via the `git-commit` skill (`.omp/skills/git-commit/SKILL.md`), Conventional Commits subject; never hand-write `git commit`; never push (AGENTS.md).
- Instrumented/manual verification: emulator `ANDROID_SERIAL=emulator-5554` ONLY — the physical phone (<device-model>) is off-limits for test runs (AGENTS.md).
- Scratch artifacts (APK dumps, screenshots) go in `tmp/` at the repo root, never `/tmp` (AGENTS.md).
- First release is FOSS-only (APK/sideload/F-Droid); Play Store work (versionCode policy enforcement, `dataExtractionRules`, store listing) stays deferred (user decision 2026-12-28).
- Version names are two-component `<major>.<minor>` (e.g. `0.1`, `0.2`) — never three components (user rule 2026-12-28); the project stays 0.x until the user declares stable and the first FOSS release is `0.1`. `versionCode = 1` and the never-regress policy comment stay as-is.
- Do not modify source code, other planning docs, or `IDEAS.md` beyond what this plan's tasks name. `IDEAS.md` already carries the matching deferral lines (Play Store release; L7 leftovers) — no tracker update is needed from this plan.

## Triage — all 11 plan-deferred rows

| # | Finding (rulings doc) | Disposition | Where |
|---|---|---|---|
| 1 | L2 `runBlocking` per provider page | **Closed** — re-verified at HEAD: all 5 `runBlocking` sites are `ContentProvider` callbacks (`LibraryProvider.kt:84,101,126,172,184`), which run on Binder pool threads, never the main thread; default query cap 200 rows; Room calls hop to Room's own executor. Restructuring to an async cursor rewrites the one component the IME process depends on for zero user-visible gain at current scale — the accepted-as-is rationale stands. | — |
| 2 | L5 single-impl `ImageSource` | **Closed** — the review's own call: cheap intent-documenting contract in `:core`; keep, stop growing (IDEAS.md already tracks the remote-source ideas behind it). | — |
| 3 | L6 `ImageImporter` pass-through | **Closed** — 28-line wrapper that gives `ImageImporterTest` (in the AGENTS data-batch list) its test target; folding into the repository is churn without benefit. | — |
| 4 | L7 Compose file splits | **Closed** — user-approved per-touch policy (rulings #6, #13); leftovers verified still present at HEAD (suppress in `SettingsScreen`/`LibraryScreen`×2/`TagManagerScreen`×2/`ImageEditorSheet`/`ShareModeDialog`/`TagSpawnCard`/`KeyboardPanel`×2) and already tracked as an `IDEAS.md` line. A forced sweep now would thread many state holders for no behavior gain — respecting the prior user decision. | — |
| 5 | L8 version `0.1-dev` / versionCode 1 | **Task 1** — FOSS-only first release makes a real `versionName` relevant before any Play concern; target `0.1` (project stays 0.x until the user declares stable, 2026-12-28); versionCode-never-regresses policy noted as a code comment for the later Play upload. | Task 1 |
| 6 | L9 `allowBackup=true` / no `dataExtractionRules` | **Closed** — `AndroidManifest.xml:19` `allowBackup="true"` is a documented decision, the app stores no secrets, and D2D-transfer-on-sideload is a feature for a FOSS release; `dataExtractionRules` is Play-only (already an `IDEAS.md` Play-Store line + backup-feature line). Backup behavior should be stated in the (user-owned DRAFT) `docs/privacy-policy.md` review, noted under Open decisions — no code task. | — |
| 7 | N1 minSdk-31 comment | **Closed** — verified correct; no action (rulings doc). | — |
| 8 | N6 comment volume | **Closed** — praise, not a finding; nothing to do. | — |
| 9 | Audit §4 testTag trim | **Closed** — re-checked the cited duplicates at HEAD: the `preview-panel`/`enable-keyboard-banner` hits in `LibraryScreenTest` are not secondary echoes — they assert banner show/hide transitions (`assertIsDisplayed`/`assertDoesNotExist` at `:267-314`) that no other suite owns; `PreviewPanelTest` owns panel geometry. Trimming would delete real assertions for "low value, cross-suite churn" (the audit's own verdict). | — |
| 10 | Audit §3 permission-denial / real-app insertion tests | **Task 2** — denial is structurally impossible in-package (documented), and real-app insertion is already PROVEN by `docs/device-verification.md` (Messages Commit Content + fallback paste, 2026-12-27; R8 release smoke 2026-12-28). What's missing is that the instrument is a log of three runs, not a re-runnable protocol: Task 2 distills it into a pre-release checklist so the FOSS release has one thing to run. | Task 2 |
| 11 | Room 3→4 migration gap | **Closed** — stale: `MIGRATION_3_4` shipped in `c8d829a`, imported in `LibraryProvider.kt` and covered by `LibraryMigrationTest` (in the AGENTS data-batch list). | — |

Net: 9 closed, 2 tasks, both small. This is the honest residue — the remediation wave already absorbed everything with teeth.

## File structure (what this plan creates/changes)

| File | Action | Responsibility |
|---|---|---|
| `app/build.gradle.kts` | Modify (Task 1) | FOSS release version: `versionName = "0.1"`, versionCode policy comment |
| `docs/device-verification.md` | Modify (Task 2) | Add a reusable pre-release manual-verification checklist section above the run logs |

No files created. No test source changes (Task 1 is build config; Task 2 is docs).

---

### Task 1: FOSS 0.1 release version hygiene (L8)

Gated on release timing (Open decision 1; the 0.x version name is already decided). Version bump only — no store assets, no Play work. Signing is strict per the 2026-12-28 user decision superseding ruling #1: release builds fail without `keystore.properties` unless `-PallowDebugSignedRelease=true`.

**Files:**
- Modify: `app/build.gradle.kts` (`defaultConfig`, lines 25-26 at `0f03f1d`)

**Interfaces:**
- Consumes: nothing from other tasks.
- Produces: `versionName = "0.1"` in the shipped APK's badging — the value the FOSS store listing / F-Droid metadata will cite.

- [x] **Step 1: Confirm the 0.1 FOSS release timing**

Do not proceed past this step without an explicit yes (Open decision 1). The version name is decided (stay 0.x → `0.1`, user 2026-12-28); what remains open is timing — if the user is not releasing yet, leave `0.1-dev` until release prep. If the user prefers a different 0.x value (e.g. `0.2`), substitute it everywhere below — versionCode stays `1` either way.

- [x] **Step 2: Edit `app/build.gradle.kts`**

Change `versionName = "0.1-dev"` to `versionName = "0.1"`, and add the policy comment above `versionCode = 1` (AGENTS magic-number comment rule):

```kotlin
        // Never regress versionCode: any future Play Store upload must use a higher
        // value than the highest one already published (policy set 2026-12-28).
        versionCode = 1
        versionName = "0.1"
```

- [x] **Step 3: Build and verify the APK reports the new version**

Run:
```bash
./gradlew :app:assembleDebug
AAPT2=$(ls -d "${ANDROID_HOME:-$HOME/Library/Android/sdk}"/build-tools/*/aapt2 | tail -1)
"$AAPT2" dump badging app/build/outputs/apk/debug/app-debug.apk | rg "^package:"
```
Expected: `package:` line contains `versionName='0.1'` and `versionCode='1'`.

- [x] **Step 4: Full build gate**

Run: `./gradlew build`
Expected: BUILD SUCCESSFUL (ktlint + detekt green — comment line ≤ 120 chars).

- [x] **Step 5: Commit via the git-commit skill**

Stage `app/build.gradle.kts` only. Subject: `chore(release): set FOSS release version to 0.1`. No push.

---

### Task 2: Pre-release manual-verification checklist (Audit §3)

The instrument for inherently-manual checks (real-app insertion, permission posture) already exists — `docs/device-verification.md` — but as three chronological run logs whose "proves / doesn't prove" conclusions are scattered. Task 2 adds a single reusable checklist at the top so the FOSS release (and any future IME-affecting change) has one protocol to run, citing the existing logs as the evidence trail. Pure docs change; no run logs are edited or deleted.

**Files:**
- Modify: `docs/device-verification.md` (insert new section after the title block, before "## Target device")

**Interfaces:**
- Consumes: nothing from other tasks.
- Produces: a `## Pre-release manual verification checklist` section — the canonical list future agents check off when running a release pass.

- [x] **Step 1: Write the checklist section**

Insert after the intro paragraph (line 3 area), before `## Target device`. Each item names the check, why it can't be automated, and the run log that last proved it:

```markdown
## Pre-release manual verification checklist

Run before every FOSS release build (and after any change touching the IME window,
insertion path, or field classification). Emulator-only checks use `emulator-5554`;
the real-device items need the owner's phone (never for automated test runs).

1. **Enable + select** — Reactum appears in the system IME picker, enables, and sets
   as default (`ime enable` / `ime set`); restore the prior default afterwards.
   Proven 2026-12-27 (phone pass, step 1).
2. **Grid renders in third-party text fields** — focusing a field in Chrome and a
   chat app shows the library grid + tag chips. Proven 2026-12-26/27.
3. **Commit Content accepted** — image tap lands as an attachment in Google Messages
   compose. Proven 2026-12-27.
4. **Fallback clipboard path** — field refusing commit shows the "Copied." toast;
   long-press Paste lands the image. Proven 2026-12-27.
5. **Password fields disabled** — web (`type=password`) and a native app field show
   "Images can't be inserted here". Web proven 2026-12-28 (R8 smoke); native app
   visually UNVERIFIED (Bitwarden FLAG_SECURE blocks capture — rely on
   `FieldStateTest`).
6. **Release R8 smoke** — assemble signed release (fails without `keystore.properties`
   unless `-PallowDebugSignedRelease=true`; verify the signer cert is the real one,
   not `CN=Android Debug`), install, confirm the IME renders and no
   `ClassNotFoundException` in logcat (reflective `ViewTree*Owner` keeps).
   Proven 2026-12-28 on emulator.
7. **Provider permission posture** — structural check, not testable in-package
   (same UID/cert by design): confirm `LibraryProvider` still declares the
   signature-level permission in `AndroidManifest.xml` and that no component
   gained `exported="true"` beyond MainActivity/ShareReceiveActivity.
8. **Cleanup** — default IME restored, release build uninstalled, `app-debug.apk`
   reinstalled (connected runs and release installs both replace it).
```

Keep the wording factual — every "Proven" date must match the run logs below it; do not mark anything proven that the logs don't record.

- [x] **Step 2: Sanity-check the document**

Run: `rg -n "^## " docs/device-verification.md`
Expected: new `## Pre-release manual verification checklist` appears directly after the title/intro and before `## Target device`; all pre-existing sections intact. Skim the rendered section against the run logs for factual agreement (dates, what was proven where).

- [x] **Step 3: Commit via the git-commit skill**

Stage `docs/device-verification.md` only. Subject: `docs: add pre-release manual verification checklist`. No push.

---

## Open decisions (need user sign-off)

1. **FOSS release timing (gates Task 1); version name DECIDED — stay 0.x → `0.1` (user 2026-12-28).** RESOLVED 2026-12-28: the user approved proceeding with the 0.1 FOSS release prep, so `versionName = "0.1"` shipped (Play Store still deferred). (Historical: the repo once did a 1.0.0 → 0.1-dev round trip, `c164d77` → `fca0e77`.) versionCode stays 1 either way.
2. **Privacy policy backup statement (no task — user-owned DRAFT).** `docs/privacy-policy.md` is already awaiting the user's review; when reviewing, confirm it states that library data is included in Android backup/device-transfer (`allowBackup="true"`, no secrets stored). `dataExtractionRules` stays a Play-time item (IDEAS.md Play Store line).

## Review Focus

- **Version regression before a future Play upload** — the comment in Task 1 is the only guard until Play work starts; the executor must not "tidy" it away.
- **Debug-signed release shipped silently** — Task 2 checklist item 6 runs a *signed* release; release builds now FAIL without `keystore.properties` unless `-PallowDebugSignedRelease=true` (strict rule superseding ruling #1, 2026-12-28), so the executor must confirm the real keystore exists and the APK signer cert is not `CN=Android Debug` — a passing build with the opt-in flag still means a debug-signed artifact.
- **Checklist drift** — every "Proven <date>" in Task 2's checklist must trace to a run log in the same file; a checklist claiming proof the logs don't back is worse than none.
- **Stale "pending" items resurrected as new work** — the web-password device re-verification note in the phone-pass log is superseded by the 2026-12-28 R8 smoke; Task 2's item 5 cites the newer evidence and must not re-flag it as open.
- **Emulator/phone rules during any verification** — checks in Task 2 that name the phone are for the owner's manual pass; an agent executing them on the emulator must use `emulator-5554` and say so, never the <device-model>.

## Self-review

- Spec coverage: all 11 rows appear in the triage table with a disposition; actionable rows (L8, Audit §3) have tasks; closed rows carry evidence re-verified at `0f03f1d` (L2 line numbers, L7 suppression grep, testTag assertion sites, Room `MIGRATION_3_4` import, L9 manifest line) — checked while writing, not assumed.
- Step scan: Task 1 has a hard sign-off gate before any edit; Task 2's single step is one docs insert with the exact content — no step decides nothing, no bodies written where a decision was still open.
- Type consistency: version values (`0.1`, versionCode `1`) identical across Triage, Task 1, and Open decisions; checklist item numbers referenced consistently.
- Review Focus: five lines, each naming an input/condition and the behavior expected; the two with testable handles (keystore presence, checklist-vs-logs agreement) are pinned in Task 2's steps; the rest are executor-discipline notes appropriate for a docs/config-only plan.
- Proportion: two tasks, one build line + one docs section; the bulk of the document is the triage evidence, which is the actual deliverable (deciding 11 dispositions honestly).