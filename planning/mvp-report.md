# Reactum MVP Readiness Report

Date: 2026-12-26 · Method: repo audit (plan, TODO, IDEAS, docs, `git log`, code, and a live `:app:assembleRelease` + APK inspection). No code changed.

## Verdict

**Partial MVP — functionally complete, not shippable.** Every phase of the roadmap is built and covered by tests: IME service, provider, import, library management, insertion with fallback, theming, and the single-APK merge all exist as committed, tested code (plan Phases 1–6 + the whole UI rewrite are checked off in `TODO.md`). What stands between this and an MVP is release plumbing and ground truth, not features: the release APK is currently signed with the **debug key** (no `keystore.properties` exists — verified with `apksigner`), the version is a placeholder (`1.0-phase1`), there is **no recorded end-to-end verification of image insertion in real third-party apps on a real device**, R8/minification is off (53 MB APK), and no store/privacy metadata exists anywhere in the repo. Biggest single gap: **a signed release artifact proven to commit an image into real apps.**

## What "MVP" means for Reactum

An Android IME (API 31+) whose keys are a grid of user-curated images, shipping as ONE APK: the user enables "Reactum" in the system keyboard picker, any text field shows the image grid, tapping an image commits it into the field via Commit Content where the field accepts images and via clipboard+prompt elsewhere (password/number fields disable the grid); the companion app imports images (photo picker, share-in), names/tags/reorders/searches them, persists them in app-private storage behind a signature-permission ContentProvider, and enables/manages the IME. Everything else is post-MVP.

## What exists and works

| Capability | Evidence | Confidence |
|---|---|---|
| 4-module architecture, single APK (`app.pjb.reactum`, IME merged) | plan §1/§2; `e191977`; app manifest has no separate keyboard APK; `e98fe97` design doc | High (code + build) |
| `:core` ImageSource contract, pure JVM, mime classifier | `9a979ad`; `core/src/test/ContractTest.kt` (JVM tests) | High |
| Room DB v1, import copy-into-private-storage, tags, reorder | `fa47b0e`, `8140767`, `3fced11`, `b148a37`; DaoTest/RepositoryTest/ImageImporterTest/ReorderTest | High (instrumented tests) |
| Library UI: grid, search, tag filter, edit sheet, tag manager, bulk delete, smart tags | `e81e1b6`, `8d923e0`, `3a06afe`, `edbe3c0`; 9 app UI test classes | High |
| Import: photo picker + share-in (quick/review) | `3fced11`, `f83751a`; ImageImporterTest, ShareReceiveTest | High |
| Signature-permission ContentProvider (`com.reactum.library`, grantUriPermissions) | `f026213`; ProviderContractTest + ProviderProbeTest cover the positive path; the guard itself is verified by design (signature-level permission — same-cert in-package test apps cannot exercise denial), denial remains a manual/structural check | High |
| IME: lean view, lazy grid load, cache/evict, field classification, disabled states | `6cea576`, `d7e8288`, `e038ec2`; ServiceSmokeTest, FieldStateTest, KeyboardPanelTest | High (emulator/instrumented) |
| Insertion: commitContent primary → clipboard URI fallback → rejection message | `db981ce`; InsertionController.kt + InsertionControllerTest; strings for both prompts | High in code; **unproven in real apps** |
| Onboarding, dynamic Material You theming, settings (theme/share-in/columns) | `1136fb5`, `9ea1187`, `1136fb5`; SettingsScreenTest | High |
| Preview handle bar rendering the real panel | `c8df13b`, `b8d99d6`; PreviewPanelTest | High |
| Release build assembles | live `:app:assembleRelease` → 53 MB `app-release.apk`, IME service present in `classes3.dex` | High |
| Animated GIF playback in grid | `c5553b3`, `4d39421` (Coil GIF decoder) | Medium (note: `PRODUCT.md` still says GIFs rejected — stale vs. code) |

## Gaps to MVP

1. **(M) Real-device insertion proof.** Insertion is verified only by instrumented tests against test fields on an emulator (a debug harness exists — `KeyboardTestScreen`, `30e51ec` — but no artifact records a real-device run in Chrome/WhatsApp/Gmail/etc.). Do a manual pass: enable IME, commit an image into ≥3 real apps (one Commit-Content field, one plain-text field via clipboard paste, one password field showing the disabled grid), record results in `TODO.md`.
   > **2026-12-26 update — partially done.** The physical phone was unreachable over wireless ADB (mDNS advertised, TCP port open, TLS handshake never completed → on-device re-pair needed; manual steps listed). An emulator substitute pass ran instead and is documented in `docs/device-verification.md`: picker, seeding, grid in Chrome + F-Droid, clipboard+prompt fallback with a real clip confirmed; Commit-Content success, password-field disabled state, and image-paste landing remain unproven (no image-accepting or secure field available offline).
2. **(S) Release signing.** `keystore.properties` is absent, so release falls back to the debug key (verified: `CN=Android Debug`). Generate the keystore, fill `keystore.properties` (template exists), rebuild, re-verify with `apksigner`. Note: this cert becomes permanent — do it before any beta.
   > **2026-12-26 update — done locally.** `reactum-release.jks` (alias `reactum`, RSA 3072, 10000 days, `CN=Reactum Release`) generated at the repo root; `keystore.properties` filled (both gitignored, verified with `git check-ignore`); `:app:assembleRelease` re-verified: `apksigner verify --print-certs` → `V2 Signer: certificate DN: CN=Reactum Release`. **The .jks and keystore.properties exist only on this machine — back them up; losing them means a new signing cert forever.**
3. **(S) Versioning.** `versionCode=1`, `versionName="1.0-phase1"` in `app/build.gradle.kts` → set a real release version.
4. **(S) Theme correctness in the panel.** `keyboard-ui/KeyboardPanel.kt` resolves its own scheme from `isSystemInDarkTheme()` and ignores the app's ThemeMode setting — the in-app preview and IME don't honor light/dark selection (the known light/dark preview issue). Users on Light mode get a dark keyboard. Fix before release; small but user-visible.
5. **(M) Size/minify.** No `isMinifyEnabled` anywhere; release APK is 53 MB. Enable R8 (verify Compose/Coil/Room keep rules) or consciously ship big — but decide, don't drift.
6. **(S) Store/privacy metadata.** Nothing in the repo covers Play data-safety, an IME privacy policy (keyboards are sensitive-input apps — Play reviews this), listing copy, or screenshots. `LICENSE` (GPLv3) exists; nothing else. Also review `allowBackup="true"` (library DB + image files get backed up) before publishing.
   > **2026-12-26 update — drafts exist.** `docs/privacy-policy.md` (facts verified against manifest/source: no INTERNET permission, no SDKs, app-private storage, signature-guarded provider, allowBackup caveat) and `docs/store-listing.md` (name, descriptions, category, content rating, data-safety answers, screenshot list) — both DRAFT pending owner review; screenshots still to capture.

## After first release

From `IDEAS.md` (each deferred for a reason) plus audit findings:

- Content-hash dedupe — real pain only at library scale.
- Bulk tagging / bulk move — multi-select delete covers the 90% case.
- Multi-tag filtering — single-tag covers v1 curation habits.
- Accent color selection — pure polish; palette/contrast work (variant C, `planning/color-palette-proposals.md`) is still in flight and should land pre-release instead.
- Remote sources (Tenor/Giphy/Unsplash) — the `ImageSource` contract waits; network + API keys change the privacy story entirely.
- Image-mode vs text-mode subtype; vertical/expand-sheet layout — revisit on usage evidence (IDEAS already names the trigger: ~20 tags/tag).
- Ktor / Haze / Firebase — optional integrations; crash reporting (e.g. Crashlytics) becomes relevant right after first users, but isn't MVP.
- R8 baseline-profile tuning, provider query benchmarking on 1000+ image libraries — optimize after real load exists.

## Release-day checklist

- [ ] `keystore.properties` filled; `assembleRelease` signed with release cert (`apksigner verify` shows non-debug DN)
- [ ] minSdk 31 / targetSdk 37 confirmed intentional (Play requires recent targets)
- [ ] Provider permission smoke on the release APK (manual check — no automated denial test exists; an ungranted out-of-package client is denied by the signature perm)
- [ ] Real-device IME pass per Gap #1 (enable → commit → fallback → disabled-field), screenshots into `tmp/`
- [ ] ThemeMode honored by IME + preview in light and dark (Gap #4)
- [ ] Real versionName/versionCode
- [ ] R8 decision made (Gap #5)
- [ ] Store metadata: title, description, screenshots, privacy policy link, data-safety form (Gap #6)

## Risks / open questions

- **R2 (plan) is the product's real risk, not code:** most fields declare no `contentMimeTypes`, so the common path is clipboard-paste, which many apps reject or paste as text-only. MVP ships honestly with the prompt UX, but adoption hinges on target apps — worth measuring in the Gap #1 pass.
- No crash reporting or analytics anywhere: first-release bugs will be invisible. Acceptable for MVP only if a small user pool is expected.
- `PRODUCT.md` capability text (GIF/video rejection) contradicts shipped code (GIF decoder wired); fix the doc when tracker hygiene next runs — this report does not edit trackers.
- Open question for the owner: beta channel (sideload/debug-key acceptable) vs. direct Play release? A debug-signed beta would defer Gaps #2/#6/#7 materially.