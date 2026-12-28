> **Plan note (added 2026-12-27):** this review was written against commit `33606f5` (one commit
> before `c8d829a feat(tags): per-smart-tag keyboard visibility toggle`). It is committed verbatim
> as the spec for `planning/2026-12-27-code-review-remediation-plan.md`, which re-verified every
> finding against HEAD `c8d829a`. Stale/corrected findings at HEAD (noted in the plan): the
> "Room 3→4 doesn't exist yet" gap is closed (`MIGRATION_3_4`, schema 4, `hiddenOnKeyboard`);
> several line numbers in files touched by `c8d829a` shifted; the H3 claim that androidx consumer
> rules keep the reflective `ViewTree*Owner` classes was checked against the resolved AARs and is
> FALSE — explicit keep rules are required, not optional.

# Reactum code review — HEAD `33606f5` (read-only)

Scope: committed state at `33606f5` only (`refactor(settings): grid columns under Appearance, Keyboard above Library`). Working-tree diffs excluded. No builds/tests/emulator run; everything below is static inspection via `git show 33606f5:<path>`. Line numbers refer to the committed file.

## Executive summary

Reactum is an unusually disciplined codebase for a solo/hobby-scale Android app: clean module boundaries (`:core` is verifiably pure JVM), a real hexagonal seam (ImageSource/LibraryClient ports with fake-backed tests), migration-tested Room schemas, signature-guarded provider, careful password-field IME classification, zero logging leaks, and Conventional-Commits history throughout. The main gaps are process-level rather than code-level: **no CI at all**, a suite that is ~90% instrumented (emulator-gated) with a handful of tautological assertions, test hooks living in production sources, release signing that silently falls back to the debug key, and R8 enabled with reflective access guarded only by an unverified claim about androidx consumer rules. Architecture-wise the design is sound but slightly over-instrumented for its size (retained `VerticalGrid` path, single-implementation `ImageSource` contract, 700–970-line Compose files with blanket complexity suppressions). Verdict: **strong foundation, adequate-to-good execution, gaps concentrated in release engineering and test-suite rigor.**

## Scorecard

| Dimension | Rating | One-line reason |
|---|---|---|
| Code quality | Strong | Idiomatic Kotlin, immutable data classes, explain-why comments, no dead markers; a few tautological tests and hook-in-production seams |
| Organization & architecture | Strong | `:core` pure, dependency direction clean, single geometry/contract sources of truth; minor cross-module constant duplication |
| Unnecessary complexity | Adequate | Mostly justified, but retained VerticalGrid path, single-impl ImageSource, and 900-line suppressed Compose files are real weight |
| Security & privacy | Good | Signature-guarded read-only provider, no SQLi/traversal, no logging, password fields disabled; debug-key release fallback and unbounded import are the dents |
| Structure & formatting hygiene | Adequate | ktlint/detekt wired and green-by-config, strings.xml everywhere, conventional commits — but **no CI**, stale docs claiming tests that don't exist |
| Test suite (added scope) | Adequate | 196 @Test + 11 kotest cases, real assertions dominate; ~90% emulator-bound, 3–4 tautologies, no CI to run any of it |
| Human-quality benchmark | Adequate/Strong | Matches Now-in-Android-style hygiene except CI, release signing discipline, and JVM-test pyramid balance |

## Findings by severity

### High

**H1. No CI — 196+ tests exist but nothing runs them automatically.**
No `.github/` directory at `33606f5` (`git ls-tree` empty; `ls .github` → No such file). `AGENTS.md` "Build & Test" documents the full matrix manually. For a repo whose own policy is "green required at every task boundary", the only enforcement is agent diligence.
*Fix:* one GitHub Actions workflow: `:core:test` + `ktlintCheck` + `detekt` on every push (cheap, no emulator); optionally a nightly `connectedDebugAndroidTest` on a emulator runner. Impact × effort: best ratio in the whole report.

**H2. Release builds silently sign with the debug key.**
`app/build.gradle.kts:58-63` — `signingConfig = if (keystoreProperties.isNotEmpty()) release else debug`. A "release" APK can be produced and shipped (or uploaded) signed with the debug key with zero warning; `keystore.properties` is gitignored (`.gitignore:91`) and does not exist in-repo, so every fresh clone hits this path. The mvp-report itself flags the last release as debug-signed.
*Fix:* fail the release build when `keystore.properties` is absent (or require `-PallowDebugSignedRelease`), and print the chosen signer in the build log.

**H3. R8 + reflective access protected only by a comment.**
`ReactumKeyboardService.tagWindowTreeOwners/reflectStatic` (`keyboard/.../ReactumKeyboardService.kt:109-165`) resolves `androidx.lifecycle.ViewTreeLifecycleOwner` / `savedstate.ViewTreeSavedStateRegistryOwner` **by string name**. Release has `isMinifyEnabled = true; isShrinkResources = true` (`app/build.gradle.kts:56-57`) and there is **no `proguard-rules.pro` in the repo** (git grep for proguard files: none). The comment at `app/build.gradle.kts:52-55` asserts androidx consumer rules keep these classes — plausible, but unverified here, and the failure mode is silent (`reflectStatic` returns null → `tag()` never runs → Compose IME may misbehave in release only). `[UNVERIFIED]` that consumer rules suffice.
*Fix:* add explicit `-keep class androidx.lifecycle.ViewTreeLifecycleOwner` / `...savedstate.ViewTreeSavedStateRegistryOwner` rules, plus a release-variant smoke test (see test gaps).

### Medium

**M1. Tautological assertions in `LibraryClientTest`.**
- `keyboard/src/androidTest/.../LibraryClientTest.kt:52-55`: `assertTrue("expected null/true/false", dark == null || dark == true || dark == false)` — passes for any `Boolean?`, including a stubbed `return null`.
- Same file `:64-68`: `flag == true || flag == false` — passes unconditionally.
- `:39-42`: `columns in 2..5` and `:31-34`: `metas.size <= 2` — near-tautologies that only fail on a wildly broken client.
These would still pass if `LibraryClient` were deleted and replaced with constants. The file's own header admits row-level truth lives in `:app` tests, but then these four tests earn little; the two smart-tag/URI tests (`:77-87`) are the only real ones.
*Fix:* delete the two boolean tautologies; assert concrete values against the seeded fixture the way `ProviderContractTest.settingsQueryReflectsStored*` already does (`ProviderContractTest.kt:224-298`), or drop the file and rely on `:app` coverage.

**M2. `ContractTest` tests its own fake and pins a default.**
`core/src/test/.../ContractTest.kt:45-54` "fake source round-trips meta" exercises `FakeImageSource` (defined at `:7-25`), not production code — it verifies the test fixture. `:29-31` "query defaults to limit 200" is a default-value pin (acceptable as a contract test, borderline). The `mimeAcceptsImages` cases (`:56-70`) are genuinely good.
*Fix:* delete the fake round-trip; keep the mime classifier and (optionally) the default pin, labeled as a contract decision.

**M3. `DaoTest.insertAppendsPositionViaMaxPositionPlusOne` tests the test's arithmetic.**
`app/src/androidTest/.../DaoTest.kt:59-66` computes `(imageDao.maxPosition() ?: 0) + 1` inside the test itself — the "+1 append" policy lives in `LibraryRepository.import` (`LibraryRepository.kt:66-70`), not the DAO, so this only proves `maxPosition()` works. The repository-level equivalent is covered in `RepositoryTest.importCopiesBytesAndInsertsRowAfterMaxPosition`, making this test redundant as well as self-referential.
*Fix:* delete, or rewrite to call `repository.import` and assert positions.

**M4. Test hooks compiled into production sources.**
`LibraryScreenHooks` (`ui/library/LibraryScreen.kt:161-177`: `intentSink`, `imeEnabledOverride`, `imeStatusPollTicks`, `imeDefaultOverride`…) and `SettingsScreenHooks` (`ui/settings/SettingsScreenHooks.kt:8-10`) are `object`s in `src/main` with mutable global state, consumed by `LibraryScreen.kt:332-335,430` and tests. They ship in release (null in production, so low risk) but violate the "no test-only surface in prod" norm and make the screens' behavior partially externally mutable.
*Fix:* acceptable short-term; longer term move behind a `BuildConfig.DEBUG`-gated interface or a constructor-injected `ImeStatusSource` port (the codebase already uses this pattern well in `InsertionController`/`ClipboardBridge`, `InsertionController.kt:23-26`).

**M5. Unbounded import: no size or dimension cap.**
`ImageStorage.copyIn` (`data/ImageStorage.kt:25-43`) copies the full stream with no byte limit, and `probe` (`:57-61`) runs `ImageDecoder.decodeDrawable` over the full image — a multi-hundred-MB or huge-dimension shared image can exhaust storage/memory (share-in is reachable from any app via `ShareReceiveActivity`, `ui/import/ShareReceiveActivity.kt:30-52`). MIME is trusted from `contentResolver.getType` with no sniffing, and the stored extension derives from it (`:28-29`), so a mislabeled file gets a wrong extension (cosmetic, stored under a UUID name, so not a traversal risk).
*Fix:* cap `sizeBytes` during copy (e.g. 50 MB, named constant) and reject/trim beyond; optionally decode with `setTargetSize` bounds in `probe`.

**M6. Stale docs assert tests and modules that don't exist.**
- `planning/mvp-report.md` claims ProviderContractTest includes "ungranted-client denial" — `ProviderContractTest.kt` has 13 tests, none exercising permission denial (grep for `SecurityException|deni` in `:app` androidTest: no hits; the only mention is a comment in `keyboard/.../ProviderProbeTest.kt:38`). Denial genuinely can't be tested from the same package — so the doc overclaims.
- `planning/implementation-plan.md` still references the dissolved `:picker-ui` module 13 times (also `ui-rewrite-plan.md` ×16).
- `PRODUCT.md` GIF text was corrected per `3d3f974`, good; but plan/TODO drift remains.
*Fix:* correct the mvp-report claim (mark denial as "untestable in-package; verified by design + ProviderProbeTest"), sweep `:picker-ui` mentions or archive the plan docs with a banner.

**M7. No JVM-side tests for logic that doesn't need a device.**
`FieldState` classification (`keyboard/.../FieldState.kt:20-42`) is pure int logic yet lives in `keyboard/src/androidTest` (`FieldStateTest`, 8 tests) requiring an emulator; `mimeAcceptsImages` was correctly put in `:core` — the same move applies to `isHostileInputType` (InputType constants are available on JVM via a stub or by extracting the bit math). Same for `TagOrdering` (already in core — good) and the settings coercion logic (`SettingsRepository.gridColumns` coercion is tested only instrumented, `SettingsRepositoryTest.kt:68-75`).
*Fix:* extract classification bit-math into `:core` (or a `jvmTest` with `android.text.InputType` constants mirrored) and run it in `:core:test`.

### Low

**L1. Provider ignores `projection`/`sortOrder`/`selection` semantics but that's safe.** `LibraryProvider.query` (`provider/LibraryProvider.kt:43-58`) only matches the literal `selection == "limit"` (`:60-63`); no caller string reaches SQL (Room DAO calls), so no injection. Negative `limit` yields an empty cursor (loop condition `offset < limit` false, `:69`), huge limit pages at `CHUNK=256` until drained — bounded by DB size. Fine as-is; worth a one-line KDoc that projection/sortOrder are intentionally ignored (a future caller passing them gets silent wrong results).

**L2. `runBlocking` on binder threads.** `LibraryProvider.kt:73,90,115,157` wraps DAO calls in `runBlocking` per page/request. Providers run on binder threads (not main), so this is tolerable, but the chunked loop re-enters `runBlocking` per 256 rows; a single `withContext(Dispatchers.IO)`-style suspend fan-out or one blocking transaction would be cleaner. Low priority at 200-row default limit (`DEFAULT_QUERY_LIMIT`, pinned in `ContractTest.kt:29`).

**L3. Cross-module constant duplication.** `LibraryClient` (`keyboard/.../LibraryClient.kt:45-63`) re-declares the authority and every column name as string literals "mirroring LibraryContract" (`:app`), because `:keyboard` cannot depend on `:app`. Drift is possible (a renamed column breaks the IME silently → falls back to defaults). The contract object could live in `:core` (pure JVM, no android types needed except `Uri` — could store strings and let each side build URIs).

**L4. Retained `VerticalGrid` alternative path.** `keyboard-ui/.../KeyboardGridLayout.kt:17` + two `LazyVerticalGrid` branches in `KeyboardPanel.kt:556-557,648-649`, explicitly "retained alternative… no user-facing setting exists" (`KeyboardGridLayout.kt:4-8`). Dead-by-design code in the hottest shared file (690 lines). Git history preserves it; TODO.md tracks the real two-row design. Recommend deleting the enum branch and re-adding when the settled two-row design lands — the comment even says a one-line caller change suffices, which is false while the branch exists.

**L5. Single-implementation `ImageSource` contract.** `:core`'s `ImageSource` has exactly one production implementation (`LocalLibrarySource`) plus test fakes; the IME side never implements it (it uses the `ImageLibrary` port over the provider). The contract is half-used: `ImageMeta`/`SourceQuery`/`TagOrdering`/`mimeAcceptsImages` earn their place, the interface itself is speculative. Keep (cheap, documents intent) but stop growing it; the docstring's "plug-in" ambition (`ImageSource.kt:3`) is not realized anywhere.

**L6. `ImageImporter` is a 28-line pass-through.** `data/import/ImageImporter.kt:14-28` adds only `nameOverride` plumbing over `LibraryRepository.import` + `setTags`. Harmless, but it's a class that exists mostly to give tests a target; folding into the repository or a top-level function would remove a layer. Not worth churn unless touched anyway.

**L7. Blanket complexity suppressions on 5 Compose files.** `@Suppress("LongMethod","CyclomaticComplexMethod")` at `SettingsScreen.kt:131,611`, `LibraryScreen.kt:185`, `TagManagerScreen.kt:94,471`, `ImageEditorSheet.kt:69`, plus `KeyboardPanel.kt:109,350` (keyboard-ui). Each carries a why-comment (good), and the files are 421–974 lines. The suppression is honest, but `SettingsScreen.kt` at 974 lines and `LibraryScreen.kt` at 881 are past the point where "cohesive surface" stops being verifiable by review. Extract sub-sections (e.g. the ShareModeDialog morph at `SettingsScreen.kt:600-760` is already a self-contained composable — move it to its own file) rather than adding more suppressions.

**L8. Version hygiene.** `versionName = "0.1-dev"`, `versionCode = 1` (`app/build.gradle.kts:25-26`) after a 1.0.0 → 0.1-dev round trip (`c164d77` → `fca0e77`). Fine pre-release; just ensure versionCode never regresses before Play upload.

**L9. `allowBackup=true` with no `dataExtractionRules`.** `app/src/main/AndroidManifest.xml:19` + decision comment `:15-16`. User library (DB + images) backs up to cloud; no secrets stored, so acceptable — but Android 12+ best practice is explicit `dataExtractionRules`/`fullBackupContent` scoping, and D2D transfer of a potentially large library may surprise. Documented decision; leave, but revisit at Play submission.

### Nit

- **N1.** `ShareReceiveActivity.kt:33` comment "minSdk is 31" — verified correct against `app/build.gradle.kts:23` (`minSdk = 31`); the API-33 `getParcelableExtra` guard is legitimate.
- **N2.** `KeyboardPanelTest.probeBoxWrapsContentInHost` (`:419-427`) hardcodes density `3f` — emulator-specific; would fail on a 2.75x device. Use `resources.displayMetrics.density` like the sibling test does (`:362`).
- **N3.** `ReorderTest.dragHandleOnEveryCell` (`ReorderTest.kt:72-81`) uses `repeat(50) { Thread.sleep(100) }` polling — replace with `rule.waitUntil`.
- **N4.** `ServiceSmokeTest.serviceBindsAndReturnsInputViewUnder500ms` (`:33-43`) pins a 500ms wall-clock budget — flaky on loaded CI; consider 2–3s or a warm-up pass.
- **N5.** `LibraryProvider` authority `com.reactum.library` differs from the app package `app.pjb.reactum` (intentional, `LibraryContract.kt:7`), but `LibraryClient.BASE` (`:45`) and `DebugSeeder.PROVIDER_AUTHORITY` (`data/seed/DebugSeeder.kt:19`, = the FileProvider authority) make three authority strings float around; one `:core` constants home would help (see L3).
- **N6.** Comment volume is high but genuinely "why"-oriented with dates and decision refs — above average; a few narrate layout ("chips box dominates the bottom row", `KeyboardPanelTest.kt:386-388`) which is fine in tests.

## What's genuinely good

- **`:core` purity is real.** `core/build.gradle.kts` is `kotlin.jvm` only; the sole `android` mention in `core/src/main` is a comment (`ImageSource.kt:3`). JVM tests run without a device.
- **Provider is read-only and structurally safe.** Mutators throw `UnsupportedOperationException` (`LibraryProvider.kt:175-191`), `openFile` resolves through a DB lookup so `relPath` is never caller-controlled (`:148-161`), tags join with `\u001F` documented in the contract (`LibraryContract.kt:36-42`).
- **Password-field IME classification is thoughtful** — mask-based (class + variation) handling of Chrome's WEB_PASSWORD / VISIBLE_PASSWORD quirks with a device-pass citation (`keyboard/.../FieldState.kt:8-32`), and `FieldStateTest` covers each variant including flag-bit noise.
- **Migration tests build real old-schema file DBs with identity hashes** and assert transformations + backfill idempotency (`LibraryMigrationTest.kt:30-148,194-238`) — well above typical practice.
- **Test seams via ports**: `ClipboardBridge` (`InsertionController.kt:23-26`), `ImageLibrary` (`LibraryClient.kt:11-39`), `GridCache` fake-driven eviction tests with virtual time (`GridCacheTest.kt:84-150`) — real behavior tests, not mocks-of-mocks.
- **Zero `Log.*`/`println` in any main source** (grep clean) — no name/URI leakage; debug surface (`DebugSeeder`, `KeyboardTestScreen`, nav routes) is `BuildConfig.DEBUG`-gated at every entry (`DebugSeeder.kt:90,121`; `ReactumNav.kt:29-44`).
- **Geometry as named, tested constants**: `KeyboardGeometry.kt` constants + `KeyboardGeometryTest` formula/curve/clamp tests; preview height asserted equal to the IME formula (`KeyboardPanelTest.kt:356-414`, `PreviewPanelTest.kt:595,681`).
- **Repo hygiene**: Conventional Commits across 60+ commits, schemas exported (`app/schemas/.../1-3.json`), keystore gitignored with example template, `tmp/` gitignored, ktlint+detekt actually wired (`config/detekt/detekt.yml` is minimal-but-honest: 12 lines, `buildUponDefaultConfig = true`).
- **Single-source-of-truth discipline** is visible in comments that explicitly forbid divergence (GridCache "must not re-sort", `GridCache.kt:35-39`; tag creation "the ONE entry point", `LibraryRepository.kt:98-102`).

## Test audit (added scope)

### 1. Inventory

| Module / suite | Files | @Test | Type | Approx cost | Covers |
|---|---|---|---|---|---|
| `core/src/test` | 2 (`ContractTest`, `TagOrderingTest`) | 11 kotest cases (0 `@Test`) | Pure JVM (kotest/JUnit5) | <5 s | mime classifier, SourceQuery default, tag ordering rules |
| `keyboard/src/test` | 2 (`GridCacheTest`, `KeyboardGeometryTest`) | 11 | Pure JVM | <5 s | cache load/evict/cancel with virtual time; geometry formula, clamps, step bounds |
| `keyboard/src/androidTest` | 7 | 36 | Instrumented | ~1–2 min | field classification (8), insertion fallback (3), GridCache-via-provider probe (1), client contracts (7), service bind budget + reload (3), panel surface (11), disabled/empty smoke (3) |
| `app/src/androidTest` data/provider | 8 | 59 | Instrumented | ~2–4 min | DAO (11), migrations (3), repository (13), importer (8), settings repo (4), LocalLibrarySource (4), DebugSeeder (2), provider contract (13), fixtures |
| `app/src/androidTest` UI | 9 | 105 | Instrumented Compose | ~4–8 min | LibraryScreen (27), PreviewPanel (26), TagManager (11), Settings (8), ImageEditorSheet (8), ShareReceive (4), Reorder (3), Recreate (2), Navigation (2) |
| **Total** | **29 files** | **196 `@Test` + 11 kotest** | **~11% JVM / ~89% instrumented** | **~8–15 min full instrumented** | |

Nothing in `app/src/test` (no JVM tests in `:app`); `:keyboard-ui` has **zero** tests of its own (covered transitively via `:keyboard` and `:app` preview tests).

### 2. Do the tests make sense?

Mostly **yes** — the data-layer suites are behavior-driven with concrete expected lists (`DaoTest.kt:99-109` gap-free reorder, `RepositoryTest` createTag/rename invariants `:123-212`, `LibraryMigrationTest` real-schema upgrades, `GridCacheTest` eviction-cancel semantics). Exceptions (would still pass if the implementation were stubbed):

- `LibraryClientTest.kt:52-55` (`dark == null || true || false`) and `:64-68` (`flag == true || false`) — **pure tautologies** (see M1). `:39-42` and `:31-34` are weak range pins.
- `ContractTest.kt:45-54` — tests `FakeImageSource`, i.e., the fixture (M2).
- `DaoTest.kt:59-66` — test-side arithmetic (M3).
- Brittle pins: `KeyboardPanelTest.kt:426` hardcoded density `3f` (N2); `ServiceSmokeTest.kt:43` 500 ms budget (N4); exact 56.dp chip-box height pins (`KeyboardPanelTest.kt:390-395`) are deliberate drift guards and OK, but they will fire on any intentional chip redesign — acceptable, just know it.
- Order/shared-state dependence: `UiTestFixtures.ensureReady()` is process-once and mutates the **real** app DB (`UiTestFixtures.kt:73-80`); `LibraryRecreateTest.tearDown` (`:41-46`) manually restores shared preview state "so later classes don't inherit" — explicit acknowledgement of cross-class coupling. Isolated-DB tests (`useIsolatedDb`, `:97-122`) deliberately leak file DBs; documented, fine.
- `NavigationTest.libraryScreenShowsAtStart` (`:25-27`) is a smoke/wiring test — low value but harmless.

### 3. Missing tests (risk-ranked)

**Worth adding now (cheap, high value):**
1. **CI runner for what exists** (H1) — without it every other item is theoretical.
2. **Release-variant smoke** (H3): assemble release, install, run `ProviderProbeTest` + `KeyboardSmokeTest` against it — the only way to validate the R8/reflection claim.
3. **`openFile` negative cases**: bogus id, `images/abc/file`, extra segments → null (provider `:148-161` guard clauses currently untested for the reject paths; only the happy path at `ProviderContractTest.kt:214-220`).
4. **Import failure paths**: unreadable URI / `SecurityException` from `copyIn` (`ImageStorage.kt:31-33` throws `FileNotFoundException`) — no test asserts the share-in flow survives a dead URI.
5. **DataStore corruption**: out-of-band garbage `theme` string → `toEnumOrNull` fallback (`SettingsRepository.kt:55-60`) — one instrumented test writing a raw pref.
6. **Field classification on JVM** (M7) — move bit-math to `:core`, run in `:core:test`.

**Not worth it / can't automate here:**
- Provider **permission denial** from a third-party app: impossible in-package (both sides same UID/cert by design — the guard is documented-degraded, `app/src/main/AndroidManifest.xml:4-10`); would need a second test app. Mark as manual/structural, fix the mvp-report claim (M6).
- Real-app insertion (Commit Content vs clipboard) in third-party apps: inherently manual; `docs/device-verification.md` already records a real-device pass — the right instrument for this.
- Preview==IME parity beyond geometry: already heavily covered (`PreviewPanelTest` 26 tests share the panel); more would be duplication.
- Room 3→4: doesn't exist yet; when it does, follow the `LibraryMigrationTest` pattern (exported schemas make this easy).

### 4. Redundant tests (merge/delete)

| Duplicate | Keep | Delete/merge |
|---|---|---|
| Reorder: `DaoTest.updatePositions…` (`:99-109`), `RepositoryTest.reorderPersistsGapFreePositions`, `ReorderTest.repositoryReorder…` (`:44-65`) | Repository-level (covers DAO through the real path) | The `ReorderTest` repository copy; keep `DaoTest` only as a DAO unit if desired |
| Settings seam: `ProviderContractTest.settingsQueryReflectsStored{GridColumns,WallpaperColors,KeyboardHeightStep}` vs `LibraryClientTest` range pins | ProviderContractTest (concrete values) | LibraryClientTest's four weak tests (M1) |
| Position-append: `DaoTest.insertAppends…` vs `RepositoryTest.importCopies…` | RepositoryTest | DaoTest copy (M3) |
| Tag ordering: `TagOrderingTest` (JVM) vs `GridCacheTest.chipsOrder…` vs `ProviderContractTest` chip-order agreement | All three actually test different layers (rule / cache assembly / provider agreement) — keep, they're the point of `14cf8df` | — |
| testTag existence checks (e.g. `preview-panel`, `enable-keyboard-banner` re-asserted across Library/Preview/Recreate suites) | One owner per tag | Trim secondary `assertExists` where the same tag is already the primary assertion |

### 5. Strategy & infrastructure

- **Pyramid is inverted**: ~89% instrumented. The codebase already demonstrates the fix (ports in `:core`, `ClipboardBridge`, fake `ImageLibrary`) — extend it: field classification, settings coercion, and provider row-mapping (`cursorRow`, `LibraryProvider.kt:135-145`) are all JVM-testable with a little extraction.
- **No CI** (H1) — the single biggest infra gap; also means the AGENTS-documented "connected runs uninstall the APK / wipe the seed" side effects are only managed by human memory.
- **Emulator-state reliance**: default-IME fragility is documented in AGENTS (Reactum-as-default displaces sheets) and handled via `imeDefaultOverride` hooks (M4); `UiTestFixtures.ensureReady` mutating the real DB once per process is pragmatic but means any test forgetting `useIsolatedDb` leaks into the app's real library.
- **Hardcoded waits**: `Thread.sleep` loop in `ReorderTest.kt:74-80`, polling helpers in `ShareReceiveTest` (`waitForReviewSheet`, `observeSystemUiLightFlag` polling system UI flags — clever but timing-bound); prefer `waitUntil`/Espresso idling.
- **Fixtures quality is high**: `UiTestFixtures` (isolated DB + Koin swap + ViewModel-store clear with a *why* comment, `:124-134`), Base64 image constants, MediaStore seeding with IS_PENDING hygiene (`:196-216`). `LibraryScreenHooks`/`SettingsScreenHooks` are the weak spot (M4).
- **Split invocations** (data vs UI class lists in AGENTS) are a good manual iteration strategy; a CI job could encode exactly those two commands.

**Suite health: Adequate** (not Thin — coverage is broad and most assertions are real; not Strong — tautologies, no CI, device-bound logic). Biggest risks: (1) nothing runs automatically, (2) release-surface unverified under R8, (3) provider reject paths and import failures untested.

## Top 10 prioritized recommendations (impact × effort)

1. **Add CI**: JVM tests + ktlint + detekt on push; nightly instrumented run. *(High impact, low effort)*
2. **Fail release builds without a real keystore** instead of silent debug-key fallback (`app/build.gradle.kts:58-63`). *(High, low)*
3. **Pin the reflective androidx classes with explicit R8 keep rules** + a release-variant smoke run (`ReactumKeyboardService.kt:151-165`). *(High, low)*
4. **Delete/replace the 5 tautological-or-self-referential tests** (M1–M3) and let `ProviderContractTest`/`RepositoryTest` own those invariants. *(Medium, trivial)*
5. **Extract field-classification + settings-coercion logic to `:core` JVM tests** (M7) — shifts the riskiest IME logic off the emulator. *(Medium, low)*
6. **Cap import size/dimensions** in `ImageStorage.copyIn`/`probe` (M5). *(Medium, low)*
7. **Fix stale docs**: mvp-report's phantom denial test; `:picker-ui` mentions in plans (M6). *(Medium, trivial)*
8. **Delete the retained `VerticalGrid` branch** (L4) and stop the `ImageSource` "plug-in" narrative from growing (L5); move provider contract constants to `:core` (L3). *(Medium, medium)*
9. **Break up the 900-line Compose files** by extracting already-cohesive sub-composables (ShareModeDialog morph, banner, chips row) instead of adding suppressions (L7). *(Medium, medium)*
10. **Add provider reject-path and import-failure tests** (test-audit §3 items 3–4) and swap `Thread.sleep` polling for `waitUntil` (N3–N4). *(Low-medium, low)*

## Research / sources consulted

- OWASP MASVE/MASVS via web search: **MASWE-0030 Improper Use of the Clipboard** (clipboard used only with user intent — Reactum writes a URI clip on explicit tap, compliant); **MASTG-KNOW-0117 Android ContentProvider** (exported/permission/grantUriPermissions checklist — matches the manifest audit); **OWASP Mobile Top 10 2024**; **MASTG-BEST-0052 Restrict Access to App Components** (exported-component audit — MainActivity/ShareReceiveActivity exported by necessity, provider signature-guarded, FileProvider not exported).
- Well-known guidance applied from training (no live fetch): Android official architecture guidance (UI/domain/data layering, Now in Android conventions — single-activity + Compose + Room + DataStore matches), Google Play IME/clipboard/data-safety policies (IMEs must not read clipboard content — Reactum never reads it; backup rules), Room migration testing guidance (exported schemas + upgrade tests — followed), Compose performance/accessibility basics (testTags + contentDescriptions present; semantic merge in the morph dialog), detekt/ktlint defaults.
- Context7/Gradle-awareness not needed: review is static analysis of committed source, not API usage.
- `[UNVERIFIED]` items: that androidx consumer ProGuard rules keep `ViewTreeLifecycleOwner` under R8 (H3) — no build was run; actual test runtimes are estimates from suite composition, not measurements.