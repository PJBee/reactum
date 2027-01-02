# Device Verification — IME insertion pass

Manual-style pass of the core loop: enable the Reactum IME, focus a text field in a
third-party app, insert an image from the grid, observe which insertion path the field
took. Run 2026-12-26 by an automation agent (adb-driven; no human in the loop for taps).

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
9. **Release built from the tag** — the published APK was built from the release
   tag commit (not a local working tree), and its SHA-256 was generated from
   that artifact.
10. **Currency audit dated** — every `libs.versions.toml` pin checked against
    Maven/Google metadata for this release; EOL majors or alpha-only gates
    explicitly accepted or fixed.
11. **16 KB alignment** — every `.so` in the release APK has `PT_LOAD p_align`
    of at least 16384.

## Target device: physical phone — UNREACHABLE (historical; resolved 2026-12-27, see the Real-device pass below)

The intended target was the owner's Samsung phone over wireless ADB. It could not be
reached despite repeated attempts (all from this workstation, 2026-12-26 ~12:20–13:00
local):

- `adb mdns services` initially listed `adb-<redacted-device-serial> _adb-tls-connect._tcp`
  at `<local-ip>:<port>`; the phone answered ICMP (2/2 pings, ~80–300 ms RTT).
- `adb connect <local-ip>:<port>` and `adb connect
  adb-<redacted-device-serial>._adb-tls-connect._tcp` → `failed to connect`, six attempts
  including after `adb kill-server` / fresh daemon; `nc` showed the TCP port **open**,
  so adbd was listening but the TLS handshake never completed.
- Later the mDNS advertisement disappeared entirely.

Diagnosis: wireless-ADB authorization on the phone has lapsed (locked screen and/or the
RSA fingerprint prompt was not accepted), which is exactly the state that requires
touching the device. The owner re-paired on 2026-12-27 and the pass below was run the
same day; the manual steps that follow are kept for the record. **What had remained
manual for the owner:**

1. Unlock the phone → Developer options → Wireless debugging → confirm/Re-pair (or
   toggle it off/on), accept the RSA fingerprint prompt on the workstation.
2. Re-run this pass (the exact command sequence is below) or do it by hand: enable
   Reactum in the system keyboard picker, open a chat, tap the field, tap an image.
   Check whether the image lands in the field (Commit Content) or the
   "Image copied — long-press the field and tap Paste." prompt appears (fallback).

## Emulator substitute run (sdk_gphone64_arm64, Android 16 / API 36) — historical

Run on `emulator-5554` because the phone was unreachable. **This was NOT the real-device
proof Gap #1 asks for** — it demonstrates the same code paths on a different device.
The phone repeat it asked for was performed 2026-12-27; see the Real-device pass below.
Results below.

- Device: `sdk_gphone64_arm64` emulator, Android 16 (API 36).
- Build: debug APK installed on the emulator at run time (BuildConfig.DEBUG, required
  for the seeded demo library), versionName `1.0.0`.
- Library: empty at run start (fresh reinstall during the run); seeded mid-pass via
  the debug seeder — 10 demo memes (Change my mind, Doge, First World Problems,
  Not Sure If, Larry David, Perry the Platypus, Rogers, Roll Safe, Mocking
  SpongeBob, +1), visible in the keyboard grid afterwards.
- Prior default IME (restored afterwards):
  `com.google.android.tts/com.google.android.apps.speech.tts.googletts.settings.asr.voiceime.VoiceInputMethodService`.

Steps and results (all artifacts in `tmp/phone-proof/`, gitignored):

1. **System IME picker** — Reactum's "Enable Reactum" onboarding button opens the
   system input-method picker and Reactum is listed and selectable
   (`01-ime-picker-shows-reactum.png`). Enabled + set via
   `ime enable` / `ime set`; `default_input_method` confirmed
   `app.pjb.reactum/.keyboard.ReactumKeyboardService`.
2. **Library seeding** — fresh debug install started empty (app shows "Your library is
   empty", `03-app-empty-library.png`); Settings → Developer → "Seed demo images"
   → toast "Seeded 10 images" (`04-seed-toggle.png`).
3. **Chrome (omnibox, plain-text URL field)** — focusing the omnibox shows the Reactum
   grid with the seeded memes and tag chips (`05-chrome-grid-visible.png`; before
   seeding the same field showed the empty state "No images yet — add some in the
   Reactum app"). Tapping an image → Commit Content was refused by the field and the
   **clipboard+prompt fallback** fired: the in-keyboard prompt chip (clipboard icon +
   paste action) appeared (`06-chrome-after-image-tap.png`). Long-pressing the field
   showed Chrome's **Paste** menu enabled — the URI clip really is on the clipboard
   (`07-chrome-longpress.png`). Tapping Paste inserted nothing into the URL bar
   (`08-chrome-after-paste.png`): expected, the clip is `ClipData.newUri` (an image
   URI, no text) and the omnibox only accepts text.
4. **F-Droid (search field, plain-text EditText)** — grid shows in the focused search
   field (`10-fdroid-search-grid.png`); image tap → same clipboard+prompt fallback
   chip (`11-fdroid-after-tap.png`). Long-press there offered only "Autofill" (the
   custom field was not cursor-focused), so no paste confirmation from this app
   (`12-fdroid-longpress.png`).
5. **Reactum's own debug harness** (`TestFieldActivity`, "Test keyboard" in settings) —
   text field shows the grid normally (`13-testfield.png`). This build's harness
   exposes only a text field.
6. **Default IME restored** to the pre-run value
   (`com.google.android.tts/...VoiceInputMethodService`) after the pass.

**What this run proves:** the IME enables, appears in the system picker, renders the
library grid in real third-party apps, and degrades correctly to the clipboard
fallback with a real clipboard clip when the field refuses Commit Content.

**What it does NOT prove (remains for the phone pass):**

- **Commit Content success path** — no image-accepting field was available offline
  (the emulator had no network: Chrome Discover failed, Google sign-in unreachable).
  Messaging apps that accept image commits (the product's real target) were not
  testable here.
- **Password/secure field disabled state** — no third-party password field reachable
  offline; covered only by instrumented `FieldStateTest`, not by this manual pass.
- **Fallback paste landing an image** — needs an app that pastes image URIs (e.g. a
  chat compose box); not available on this emulator.

## Real-device pass (Samsung <device-model>, 2026-12-27)

Run overnight 2026-12-26→27 by an automation agent (adb-driven, no human for taps) once
wireless ADB was re-paired.

- Device: Samsung <device-model>, **Android 17 (API 37)**, firmware
  `<firmware-build>`; tests on the cover display (1248×1972), fold closed.
- App: `app.pjb.reactum` 1.0.0, DEBUGGABLE debug build (installed by the owner). The
  library was **already populated with the owner's real memes/GIFs** — no seeding needed
  (`phone-00-library-state.png`).
- Previous default IME (restored after the pass):
  `org.futo.inputmethod.latin/.LatinIME`. Reactum was already in the enabled-IME list
  before the run and was left enabled.

Per-app results:

| App / field | Path taken | Evidence (tmp/phone-proof/, gitignored) |
|---|---|---|
| Google Messages — RCS compose box | **Commit Content accepted**: tapped image landed in the composer as an attachment chip ("Add text" + armed send). Draft removed afterwards; nothing was sent. | grid `phone-02-gmessages-grid.png`, landed `phone-03-gmessages-after-tap.png`, cleared `phone-04-gmessages-draft-cleared.png` |
| Google Messages — fallback paste | Long-press on the composer offered **Paste**; pasting the fallback clip landed the image as a composer attachment. This closes the emulator run's open item "fallback paste landing an image". | menu `phone-08b-gmsg-lp.png`, landed `phone-09-gmsg-after-paste.png`, cleaned `phone-14-gmsg-final-check.png` |
| Chrome — omnibox (text-only URL bar) | Grid renders; image tap → commit refused → **"Copied." toast** (this build's fallback UX is the `CopiedWithPrompt` toast, not an in-keyboard chip); nothing entered in the bar, as expected for a text-only field. | grid `phone-05-chrome-omnibox-grid.png`, fallback `phone-06-chrome-after-tap.png` |
| github.com/login in Chrome — web password field | **Negative finding (2026-12-27): FIXED same day.** Reactum rendered the full grid instead of the disabled state — root cause: `fieldState` exact-matched a fixed set of raw `inputType` ints, but Chrome's `ImeUtils.computeEditorInfo` emits `TYPE_TEXT_VARIATION_VISIBLE_PASSWORD` (shown-password) and ORs `TYPE_TEXT_FLAG_*` bits into web inputTypes, defeating exact match. Predicate is now mask-based (class + variation); covered by `FieldStateTest` web cases. Deeper still: `fieldState` was a plain var, so the panel never recomposed on field-to-field switches and kept the first focus's classification — now Compose state. Re-verified on emulator-5554 in Chrome (web password ↔ web text: disabled banner ↔ grid, both directions, 2026-12-27); physical-phone re-verification pending. | grid-on-password `phone-12-github-password-disabled.png`, tap-no-effect `phone-13-github-password-tap.png` |
| Bitwarden — master-password field | Field is FLAG_SECURE: `screencap` returns black, so the disabled state could not be captured. Native-app password classification remains unverified visually (covered only by instrumented `FieldStateTest`). | black capture `phone-11-bitwarden-passwordfield.png` |
| Telegram | Skipped — not signed in (onboarding screen only), no composer reachable. | `phone-01-telegram-launch.png` |

Clipboard contents could not be read back on Android 17 (`dumpsys clipboard` /
`cmd clipboard` are restricted for shell), so the clip was verified indirectly: the
Messages Paste menu appeared and pasted the right image.

Operational note: the wireless-ADB link dropped several times mid-run and needed
`adb connect` re-establishing between commands; no effect on the device or the pass.

**What this pass proves:** Commit Content success in a real image-accepting field
(Google Messages), the fallback clipboard round-trip landing an image via a real app's
Paste menu, grid rendering in third-party text fields, and correct refusal behaviour on
a text-only field.

**What remains unproven / found:**

- Web password fields were **misclassified** on this device (grid shown where the
  disabled message belongs) — root-caused and fixed 2026-12-27 (mask-based
  classification in `FieldState.kt`); device re-verification pending.
- Native password-field disabled state — unobserved (Bitwarden blocks capture).
- GIF-specific commit — not tested as a distinct subtype (same `image/*` commit path as
  the proven JPEG/PNG case).

## Release R8 smoke pass (emulator-5554, 2026-12-28)

Run by an automation agent (adb-driven) after the R8 consumer keep rules for the
reflective `ViewTree*Owner` classes shipped (`keyboard/consumer-rules.pro`). Purpose:
prove the **minified release** build still renders the Compose IME window —
`ReactumKeyboardService.reflectStatic` resolves the two androidx classes by
`Class.forName`, which R8 would otherwise rename/remove.

- Device: `sdk_gphone64_arm64` emulator (Android 16 / API 36), headless.
- Build: `./gradlew :app:assembleRelease`, signed with the local release keystore
  (gitignored `keystore.properties`); installed over the debug APK after
  `adb uninstall app.pjb.reactum` (signature mismatch otherwise).
- Static verification: `app/build/outputs/mapping/release/mapping.txt` shows identity
  mappings `androidx.lifecycle.ViewTreeLifecycleOwner ->
  androidx.lifecycle.ViewTreeLifecycleOwner:` and `androidx.savedstate.ViewTreeSavedStateRegistryOwner ->
  androidx.savedstate.ViewTreeSavedStateRegistryOwner:`; the keep rules appear in the
  merged R8 config (`configuration.txt`) and both classes are in `seeds.txt`. Before
  the rules, neither class had any mapping entry (tree-shaken) — the reflective
  `Class.forName` would have returned null in release.
- Prior default IME (restored afterwards):
  `com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME`.

Steps and results (all artifacts in `tmp/r8-smoke/`, gitignored):

1. **Chrome omnibox (plain-text field)** — Reactum enabled + set as default IME;
   focusing the omnibox rendered the release IME window with the Compose panel
   (empty-library state + tag chips + "Open Reactum app" CTA),
   `02-ime-focused.png`. No `FATAL EXCEPTION` / `ClassNotFoundException` in logcat;
   IME process alive throughout.
2. **Web password field** — local test page (served via `adb reverse tcp:8765`,
   Chrome in emulator) with `type=password` and `type=text` inputs: password field
   focus showed the disabled state **"Images can't be inserted here"** instead of the
   grid (`06-password-field-focused.png`); page load itself `05-password-reverse.png`.
3. **State restored** — release app uninstalled, `app-debug.apk` reinstalled, default
   IME back to Google LatinIME, Reactum IME disabled, `adb reverse` removed, night
   mode untouched (off).

**What this pass proves:** the release (R8-minified, shrink-optimized) build enables,
renders the Compose IME window in a third-party app, and classifies a web password
field correctly — i.e. the reflective owner tagging survives minification.

## Commands used (reproducible)

```sh
adb -s <serial> shell ime enable app.pjb.reactum/.keyboard.ReactumKeyboardService
adb -s <serial> shell ime set app.pjb.reactum/.keyboard.ReactumKeyboardService
# ... focus a field in a third-party app, tap an image ...
adb -s <serial> shell ime set com.google.android.tts/com.google.android.apps.speech.tts.googletts.settings.asr.voiceime.VoiceInputMethodService
```

Screenshots referenced by name live in `tmp/phone-proof/` (gitignored scratch).
## 0.1 release smoke pass (emulator-5554, 2026-12-28)

Run by an automation agent (adb-driven) as the FOSS 0.1 release prep pass: the first
build shipped under the two-component `versionName` rule and the strict release-signing
rule (release fails without `keystore.properties` unless
`-PallowDebugSignedRelease=true`). Purpose: re-confirm checklist item 6 (release R8
smoke) on the actual 0.1 artifact.

- Device: `sdk_gphone64_arm64` emulator (Android 16 / API 36).
- Build: `./gradlew build` then `./gradlew :app:assembleRelease` (no opt-in flag; both
  logged `Reactum release signing: keystore.properties`); `aapt2 dump badging` on
  `app/build/outputs/apk/release/app-release.apk` → `versionName='0.1' versionCode='1'`;
  `apksigner verify --print-certs` → signer `CN=Reactum Release`, SHA-256
  `fccc4431…b7ffee9a` (not `CN=Android Debug`). Artifact copied to
  `tmp/reactum-0.1-release/reactum-0.1.apk` (+ `.sha256`).
- Install: debug build uninstalled first (signature mismatch otherwise), release APK
  installed via `adb -s emulator-5554 install`.
- Prior default IME (restored afterwards):
  `com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME`.

Steps and results (all artifacts in `tmp/`, gitignored):

1. **Web password field** — Chrome focused on a `type=password` input (the 2026-12-28
   R8-smoke test page still open in the tab): the release IME rendered the disabled
   state **"Images can't be inserted here"** (`release-0.1-ime-focused.png`).
2. **Web text field / empty library** — same page's `type=text` input: the Compose IME
   window rendered the empty-library state "No images yet — add some in the Reactum
   app" + "Open Reactum app" CTA + chip row (`release-0.1-textfield-ime.png`); the
   release build's library is empty by design (no seeder), so the grid-empty state is
   the expected render.
3. **Logcat** — since install, filtered for
   `ClassNotFoundException|NoClassDefFoundError|FATAL EXCEPTION`: none (`AndroidRuntime`
   hits are only the monkey/uiautomator VM-start lines of this very pass); IME process
   `app.pjb.reactum` alive throughout (`release-0.1-logcat.txt`).
4. **State restored** — default IME back to Google LatinIME, Reactum IME disabled,
   release app uninstalled, `app-debug.apk` (0.1) reinstalled, night mode off.

**What this pass proves:** the 0.1 release-signed, R8-minified APK installs, its IME
enables and renders the Compose window (disabled banner + empty-state grid) in a
third-party app without crashes, and the artifact carries `versionName='0.1'`.

**What it does NOT prove:** insertion paths on 0.1 (grid was empty — no image to
commit; the 2026-12-27 phone pass remains the insertion evidence), and anything on the
owner's phone (not connected during this pass).

Addendum (same day): the final 0.1 artifact was rebuilt from HEAD `c2048ee` (which
replaced the Settings About card with a centered `PJBee/Reactum` / `Version 0.1`
footer) and re-signed with the same keystore; spot-check on emulator-5554 confirmed
the centered footer with tight spacing at the bottom of Settings
(`tmp/release-0.1-settings-footer.png`). Bundle SHA-256 for the final APK:
`7ccd4de23024fd88dc4073a8de49a16647db1b437baa44d2ab5fc1aa2e9de044`. The rebuild
changed only Settings UI + docs; the IME R8 evidence above still applies.

## Manual device pass (Samsung <device-model>, 2026-12-28)

Run 2026-12-28 into 2026-12-29 (UTC) on the owner's physical Samsung <device-model>
(Fold, cover display 1248x1972), Android 17, API 37, over wireless adb. A previous
worker was cancelled mid pass; this run resumed from `tmp/phone-pass-backup/`
(pre-state.txt, app-data.tar with databases/reactum.db plus 10 files/images) and
completed the checklist. The owner was present and drove the TalkBack tutorial
himself; the rest was adb driven with a screenshot or dump after each action.
Evidence lives in `tmp/phone-pass-2026-12-28/`.

Device and build. Debug 0.1, versionCode 1, DEBUGGABLE, reinstalled over the prior
worker's install with `install -r` so app data survived (10 images and the library
DB intact before and after). Release artifact for the R8 smoke:
`tmp/reactum-0.1-release/reactum-0.1.apk`, SHA-256
`c1d1d77a1e0c7a497861cebc1cea8c75306567d396c9a31a00b548c346022a00`, verified before
install. Wireless adb serials changed during the run (IP:port then mDNS name);
reconnects via `adb mdns services` each time.

1. Enable and select. Pass. Reactum appears in the system IME picker list
   (`11-ime-picker.png`, `11-ime-picker.xml`), enables, and sets as default via
   `ime set app.pjb.reactum/.keyboard.ReactumKeyboardService`; the keyboard window
   was live in Chrome (`dumpsys window` showed the Reactum surface). Default
   restored to Futo Latin (`org.futo.inputmethod.latin/.LatinIME`) after IME checks.
2. Grid in third-party fields. Pass. Chrome omnibox shows the library grid and tag
   chips (`12-chrome-omnibox-focused.png`, `12-chrome-omnibox-ui.xml`); Google
   Messages compose shows the same grid and chips (`15-msg-compose-grid.png`).
3. Commit Content accepted. Pass. Tapping a tile in Messages compose lands the image
   as a composer attachment chip, "Draft image taken at Mon, Dec 28, 11:28 PM", with
   the send button armed (`16-msg-after-tap.png`, `16-msg-after-tap.xml`). Draft
   removed with the chip's Remove button and nothing sent (`17-msg-draft-cleared.png`,
   zero Draft nodes in `17-msg-draft-cleared.xml`).
4. Fallback clipboard path. Pass with one gap. In the Chrome omnibox (which refuses
   commit) a tile tap produced the CopiedWithPrompt toast: logcat shows
   `Toast show: caller = app.pjb.reactum.keyboard.ReactumKeyboardService.toast:264`
   plus the SemClipboard clip write, and the omnibox then showed the pasted
   suggestion "Image you copied". The toast itself was not caught in any screenshot
   (capture timing), so the toast visual is unverified while the action is proven.
   In Messages, long-press on the composer showed Paste and pasting landed the image
   as an attachment (`19-msg-after-paste.png`, `19-msg-after-paste.xml`); draft
   cleared afterwards (`19b-msg-draft-cleared.xml`). Clipboard reads are restricted
   on Android 17, so the clip content was verified indirectly as on the
   2026-12-27 pass.
5. Password fields. Web pass, native unverified. A local test page served over
   `adb reverse tcp:8765` shows "Images can't be inserted here" on the password
   input (`21-pw-field-focused.png`) and the normal grid on the text input
   (`22-text-field-focused.png`). Native attempt in Bitwarden: the app is FLAG_SECURE
   so every capture is black (`23-bitwarden.png`) and the lock screen field never
   took focus under adb input, so native behavior remains unverified visually; the
   web result plus the `FieldStateTest` unit coverage carry it. `adb reverse` removed
   and the local server stopped afterwards.
6. Release R8 smoke on the phone. Pass. With the backup on disk, debug was uninstalled
   and the release APK installed; Reactum renders in Chrome with the empty-library
   state ("No images yet", `27-release-ime-chrome.png`) and logcat has zero
   Reactum related `ClassNotFoundException`/`NoClassDefFoundError`/`FATAL EXCEPTION`
   lines (`27b-release-reactum-errors.txt`; the 12 generic CNF lines in
   `27-release-logcat-errors.txt` are Samsung AOD serializer noise). Then debug was
   reinstalled and the backup restored: `run-as` listing shows databases/reactum.db
   and 10 files/images.
7. Provider permission posture. Pass (structural). From the repo manifest at the pass
   commit: `LibraryProvider` is exported with `android:permission` set to a
   signature-level custom permission; exported components are MainActivity,
   ShareReceiveActivity, and that guarded provider only; the FileProvider is not
   exported. Evidence `25-manifest-posture.txt`.
8. TalkBack grid pass. Basic pass. TalkBack (com.google.android.marvin.talkback) was
   enabled via settings with the tutorial completed by the owner. With Reactum as
   default IME, the TalkBack focus highlight renders over the Chrome page and the
   Reactum grid stays visible (`28b-talkback-reactum-grid.png`), and a double-tap on
   a grid tile fired the insertion action (same toast:264 plus clip write in logcat).
   Labels come from code: grid tiles carry `contentDescription = image.name` with
   `Role.Image`, tag chips are plain labeled buttons, and the action row has
   descriptions (`KeyboardPanel.kt`, `KeyboardTagChips.kt`). Not verified by this
   run: spoken announcements (owner observed them live, none captured), and
   explore-swipe focus movement (two adb swipes left focus on the omnibox,
   `28c-talkback-swipe-focus.png`, `28d-talkback-swipe2.png`), so focus order and
   reading order are not audited. Exact prior accessibility settings restored
   (`26-a11y-current.txt` before, `30-final-state.txt` after; no talkback entry).
9. Cleanup. Pass. Default IME back to Futo Latin; enabled input methods list restored
   to the pre-pass value (`30b-enabled-final.txt`); accessibility list restored;
   `adb reverse --list` empty; debug 0.1 DEBUGGABLE installed with the library DB and
   10 images; Messages and Chrome drafts clear; phone on the home screen
   (`30-final-state.txt`).

Proves. The debug build works end to end on the owner's real device across Chrome and
Google Messages: grid render, Commit Content attach, clipboard fallback with toast,
password-field disablement on web fields, release R8 build boots and renders with no
class errors, and TalkBack can activate grid tiles.

Does not prove. Native password-field behavior (FLAG_SECURE blocks observation), the
toast visual, TalkBack spoken announcements and focus order, and anything about the
cover-display layout beyond the single 1248x1972 screen tested.

## RTL / localization smoke check (emulator-5554, 2026-12-29)

Per-app locale pass for F-38 (TODO item 11): `adb shell cmd locale set-app-locales
app.pjb.reactum --locales ar-EG` (API 33+ per-app locale; system locale untouched, no
reboot). `he-IL` not run — `ar-EG` covers the RTL direction check. Screens exercised in
RTL: Library (grid, tag-chip row, drag-handle strips, GIF badges, selection toolbar +
per-cell check badge, search app bar, import FAB), Settings (theme segment, switches,
keyboard-size slider, section rows, back arrow), Tag manager (smart-tag row + switch,
manual rows: handle/kebab swap), preview sheet (name field, chip row, Edit/Delete row),
and the delete-confirm dialog (positive/negative swap, system-localized Cancel).

Result: **no layout defects.** All directional glyphs are `Icons.AutoMirrored.*` or
start/end-pinned; Compose mirrors Row order, chip order, FAB side, switch knobs, dialog
buttons, and selection-badge corner automatically — verified visually against the LTR
layout after resetting the locale. Untranslated English strings render with bidi
punctuation flips (expected for untranslated text; real translations would carry their
own punctuation). Plurals declare `one`/`other` only — valid for English; Arabic/Hebrew
translations would need their CLDR categories added at translation time.

**IME keyboard in RTL: NOT covered (blocked).** With Reactum as default IME, the IME
window came up empty (transparent, requested height ~144–233 px; logcat
`ImeTracker … onFailed at PHASE_IME_ON_SHOW_SOFT_INPUT_TRUE`) in Chrome's omnibox.
Reproduced identically after resetting the app locale to `en-US`, so it is not
layout-direction-specific — an environment/service-show issue on this emulator state,
recorded here as a gap, not an RTL defect. Chrome onboarding also had to be dismissed
first; the in-app search field never raised any soft IME on this emulator
(`mInputShown=false` with both IMEs defaulted), so no third-party-field IME capture
was obtainable in-session.

Cleanup: per-app locales cleared (`get-app-locales` → `[]`), demo library cleared and
seeder off, theme System / Material You off / night off (untouched), default IME
restored to Google Latin, device-side uiautomator fixture dumps removed, main debug
build relaunched and focused. Evidence: `tmp/rtl-smoke/01…23-*.png` (gitignored).

## 0.2 QA verification pass (emulator-5554, 2026-12-30)

Release-prep gate pass on merged `main` (`1851d1e` + the two docs/test commits that
follow). Run by an automation agent (adb-driven); `ANDROID_SERIAL=emulator-5554`
pinned throughout; the headed emulator was never restarted.

- **Gates** `./gradlew build :app:lintRelease detekt ktlintCheck`: first invocation
  failed on `:app:lintAnalyzeDebugUnitTest` / `:app:lintAnalyzeDebugAndroidTest`
  (`FileNotFoundException` on KSP-generated `SmartTagDao_Impl.kt` /
  `TagDao_Impl.kt`). Root cause: `:app:kspReleaseKotlin` executed in parallel and
  regenerated `app/build/generated/ksp/release/` while the lint tasks analyzed it
  (task-order evidence in the build log). Rerun of the identical command was green
  in 58s; the files existed before and after. Transient local build-state race, not
  a code failure; CI (fresh runners) was green on the same commit throughout.
- **Unit tests**: 40 (core 20, app 6, keyboard 14), 0 failures.
- **Instrumented** (AGENTS split batches): data+provider 12 classes / 110 tests
  (incl. `ImportFailureKindTest` 10) 0 failures; UI/Compose 9 classes / 104 tests —
  first run had 2 failures in `PreviewPanelTest` (`settingsExpandedStateCarriesBackToLibrary`,
  `settingsBackCollapsesPreviewBeforeLeaving`) waiting on the `search-field` testTag
  removed by the 0.2 search removal (`2202629`); CI does not run instrumented tests,
  so the stale anchor shipped unnoticed. Anchors moved to the Library top bar's
  `settings` action (`9832bc7`); rerun 104/104 green. `:keyboard:connectedDebugAndroidTest`
  7 classes / 34 tests 0 failures. Backup export/restore round-trip is covered by
  the instrumented `BackupArchiveTest` / `LibraryExporterTest` / `RestoreTest`
  (20 tests); no manual SAF round-trip was performed.
- **Release artifact** (no publish): `app/build/outputs/apk/release/reactum-0.2.apk`,
  4,032,559 bytes; `apksigner verify --print-certs` → `CN=Reactum Release` (not
  `CN=Android Debug`); `aapt2 dump badging` → `versionName='0.2' versionCode='2'`;
  merged baseline profile carries 787 `app/pjb/reactum` rules (> 0); every `.so`
  (4 ABIs × 2 libs) has `PT_LOAD p_align` ≥ 16384. SHA-256 of the local artifact:
  `bad1e7871c947f56d88a22e5e18977758ad5540d1771e1d9bd789e95339f94b8` (the published
  hash is generated by the release workflow from the tag build).
- **Release R8 install smoke: BLOCKED (environmental).** Installing the release APK
  and setting it default, the IME window never shows: `ImeTracker … onFailed at
  PHASE_IME_ON_SHOW_SOFT_INPUT_TRUE` on field focus, reproduced after re-`ime set`
  and after force-stopping the service. Same symptom and phase as the 2026-12-29
  RTL-gap record above, i.e. it predates all 0.2 code; a Google LatinIME control on
  the same Chrome page shows normally, and the Reactum process logs no crash,
  `ClassNotFoundException`, or `FATAL EXCEPTION`. The 2026-12-28 R8 smoke remains
  the evidence for the reflective-owner keep rules, which 0.2 does not touch.
  Checklist item 6 therefore remains open for the 0.2 tag build; the owner may want
  a headless-emulator or phone repeat before tagging.
- **State restored**: release APK uninstalled, `app-debug.apk` reinstalled (empty
  library, seeder off, theme System / Material You off / night off untouched),
  default IME Google Latin, Reactum IME disabled, Reactum focused on screen,
  `adb reverse` removed, local test server stopped.

## 0.3 QA verification pass (emulator-5554, 2026-12-30)

Release-prep gate pass on `main` @ `79f478d` (two-state Import FAB) plus the
docs/tracker commits that follow. Run by an automation agent (adb-driven);
`ANDROID_SERIAL=emulator-5554` pinned throughout; the headed emulator was never
restarted.

- **Gates** `./gradlew build :app:lintRelease detekt ktlintCheck`: green on the
  first invocation (no repeat of the 0.2 KSP/lint parallel race).
- **Unit tests**: 52 (core 20, app 18, keyboard 14), 0 failures.
- **Instrumented**: full `:app:connectedDebugAndroidTest` 235 tests, 0 failures
  (includes the new `BackupDialogsTest`, `ThemeRevealTest`, and the two-state FAB
  coverage in `LibraryScreenTest`); `:keyboard:connectedDebugAndroidTest` 32
  tests, 0 failures. `app-debug.apk` reinstalled after the `:app` run uninstalled
  it, before the keyboard run.
- **Release artifact** (no publish): `app/build/outputs/apk/release/reactum-0.3.apk`,
  4,050,055 bytes; `apksigner verify --print-certs` → `CN=Reactum Release` (not
  `CN=Android Debug`); `aapt2 dump badging` → `versionName='0.3' versionCode='3'`;
  merged baseline profile carries 787 `app/pjb/reactum` rules (> 0). Local SHA-256:
  `a979af3505dd722d7118544cc088feb887bf919471cc39dc3cf6e990e0338080` (the
  published hash is generated by the release workflow from the tag build).
- **Emulator smoke** (debug build, uiautomator + adb): empty library shows the
  extended "+ Import" button and tapping it opens the system photo picker (back
  returns to the library); after enabling the debug "Seed demo images" switch the
  button is the icon-only "Import images" FAB and also opens the picker; the header
  search action opens the in-place pill, typed queries land in the field, and the
  close X clears the query and restores the title; Settings shows "Version
  0.3-dev"; toggling Material You (theme reveal) left the process alive with no
  `FATAL EXCEPTION` in logcat. The 0.2 release-install IME-show blocker was not
  re-exercised (system IME kept at Google Latin per the AGENTS.md UI-run guidance);
  that caveat remains open for the tag build.
- **State**: `app-debug.apk` (post-connected-run reinstall) foregrounded on the
  library with the debug seed library present; default IME Google Latin; device-side
  uiautomator dumps removed. Emulator not killed; phone untouched.

## 0.3.1 QA verification pass (emulator-5554, 2026-12-30)

Fix-only release boundary on `main` @ `a238d70` (header dead-space fix `f2e4778`,
stock tag glyph `a238d70`) plus the docs commits that follow. Run by an automation
agent (adb-driven); `ANDROID_SERIAL=emulator-5554` pinned; the headed emulator was
never restarted.

- **Gates** `./gradlew build :app:lintRelease detekt ktlintCheck`: green on the
  first invocation.
- **Unit tests**: 52 (core 20, app 18, keyboard 14), 0 failures.
- **Instrumented**: two full-suite attempts aborted mid-run (`status -1`, no crash
  or LMK evidence in logcat — environmental); per AGENTS.md the split batches were
  run instead and completed clean: data + provider 109 tests and UI/Compose 127
  tests, 0 failures each (236 total, the expected full-suite count).
  `:keyboard:connectedDebugAndroidTest` aborted twice (first with the app package
  uninstalled, then mid-run `status -1`) and passed 32/32 on the third attempt;
  the keyboard modules are unchanged since the green 0.3 boundary run
  (`git log v0.3..HEAD -- keyboard/ keyboard-ui/` empty).
- **Release artifact** (no publish): `app/build/outputs/apk/release/reactum-0.3.1.apk`,
  4,050,059 bytes; `apksigner verify --print-certs` → `CN=Reactum Release` (not
  `CN=Android Debug`); `aapt2 dump badging` → `versionName='0.3.1' versionCode='4'`;
  merged baseline profile carries 787 `app/pjb/reactum` rules (> 0). Local SHA-256:
  `755602aca721c31c0c392225192eda58a7cb8e7ab016dc10cc548023a523f171` (the published
  hash is generated by the release workflow from the tag build).
- **Emulator smoke** (release build, uiautomator + adb): the header gap between the
  search action and the gear is inert — tapping it leaves `mInputShown=false` with
  no focused field (the 0.3-era dead-space trap); the search action opens the
  in-place pill and the close X restores the title action; the header exposes the
  tag action (stock glyph, see `tmp/tag-icon/` evidence); Settings shows
  "Version 0.3.1"; no `FATAL EXCEPTION` in logcat. Fix evidence:
  `tmp/header-dead-space/`.
- **State**: release `reactum-0.3.1.apk` installed and foregrounded on the library
  (owner instruction: do not replace with debug); default IME Google Latin;
  device-side uiautomator dumps removed. Emulator not killed; phone untouched.

## 0.4 QA verification pass (emulator-5554, 2026-12-31)

Motion-and-polish release boundary on `main` @ `80a4351` plus the docs commits that
follow. Run by an automation agent (adb-driven); `ANDROID_SERIAL=emulator-5554`
pinned; the headed emulator was never restarted; phone untouched.

- **Gates** `./gradlew build :app:lintRelease detekt ktlintCheck`: first invocation
  failed with the known transient KSP/lint race (`lintAnalyzeDebug*` hit
  `FileNotFoundException` on KSP-generated DAO impls while `ksp*` tasks ran in
  parallel — same signature as the 0.2 boundary); the single retry was green.
- **Unit tests**: 55 (core 20, app 18, keyboard 17), 0 failures.
- **Instrumented**: `:keyboard:connectedDebugAndroidTest` 34/34 with `app-debug.apk`
  installed (provider-backed probe included); full `:app:connectedDebugAndroidTest`
  226/226 across 24 classes, 0 failures. Note on counts: an earlier report of
  "452/452" was a parser double-count (226 nested suite tests + the 226 root
  `tests` attribute of the same aggregate XML); the real full-suite count is 226.
- **Release artifact** (no publish): `app/build/outputs/apk/release/reactum-0.4.apk`;
  `apksigner verify --print-certs` → `CN=Reactum Release` (not `CN=Android Debug`);
  `aapt2 dump badging` → `versionName='0.4' versionCode='5'`; merged baseline profile
  carries 787 `app/pjb/reactum` rules (> 0). Local SHA-256:
  `4f5aaaf5573d24165ac204a5f3246ce663ef26550779146acb74acfb738c701d` (the published
  hash is generated by the release workflow from the tag build).
- **Emulator smoke** (debug build, seeded 10 demo images, Reactum enabled and set as
  default IME, keyboard size Short): Test keyboard screen shows the compact IME with
  the full-bleed image strip and trailing-only edge fade
  (`tmp/qa04-smoke/test-keyboard-ime.png`); long-pressing the row's previous-keyboard
  button opens the system picker (`tmp/qa04-smoke/prev-keyboard-longpress-picker.png`),
  as does the screen's round keyboard button
  (`tmp/qa04-smoke/round-button-picker.png`); the back arrow retracts the IME when
  leaving the screen (`mInputShown=false` afterwards); the row's flower button opens
  the app's library with the IME hidden. The 0.2-era environmental IME-show blocker
  did not reproduce on this boundary (the IME showed normally on the test field).
- **State**: library foreground with the seeded library present; Reactum default and
  active; IME hidden; device-side uiautomator dumps removed. Emulator not killed;
  phone untouched.

## 0.5 QA verification pass (emulator-5554, 2027-01-01)

Feature-release boundary on `main` @ `b65f7dd` plus the release-prep commits that
follow (version bump, TODO prune, notes/privacy/cadence docs). Run by an automation
agent (adb-driven); `ANDROID_SERIAL=emulator-5554` pinned; the headed emulator was
never restarted; phone untouched.

- **Gates** `./gradlew build :app:lintRelease detekt ktlintCheck`: green on the first
  invocation (no transient KSP/lint race this boundary).
- **Unit tests**: 55 (core 20, app 18, keyboard 17), 0 failures.
- **Instrumented**: `:keyboard:connectedDebugAndroidTest` 41/41 with `app-debug.apk`
  installed; full `:app:connectedDebugAndroidTest` 230/230, 0 failures/errors/skips
  (counts parsed from the aggregate result XMLs' root `tests` attribute, cross-checked
  against `<testcase` element counts — no double-count).
- **Release artifact** (no publish): `app/build/outputs/apk/release/reactum-0.5.apk`;
  `apksigner verify --print-certs` → `CN=Reactum Release` (not `CN=Android Debug`);
  `aapt2 dump badging` → `versionName='0.5' versionCode='6'`; merged baseline profile
  carries 787 `app/pjb/reactum` rules (> 0). Local SHA-256:
  `17f448899919b72b98618442dc0ce231918e696bb066be8c8f2ca5a58ce74fc1` (the published
  hash is generated by the release workflow from the tag build).
- **Emulator smoke** (debug build, seeded 10 demo images via the debug switch, Reactum
  enabled and set as default IME, keyboard size Short, light theme):
  - Compact IME with hide-keyboard chevron on the left seat and the single
    previous-keyboard icon on the right (`tmp/qa05-smoke/test-keyboard-ime.png`); the
    chevron hides the IME (`mInputShown=false` afterwards); long-pressing the keyboard
    icon opens the system picker (`tmp/qa05-smoke/longpress-picker.png`).
  - The strip's Open Reactum tile sits at the scroller end
    (`tmp/qa05-smoke/open-app-tile-end.png`); tapping it from another app (Chrome)
    launches the app's MainActivity (`tmp/qa05-smoke/chrome-strip-end.png`). Caveat:
    when Reactum is already foreground on the Test keyboard screen, the same
    `startActivity` reuses the existing task (standard launch mode, duplicate launch at
    top) so no visible navigation occurs; the handler is byte-identical to the 0.4
    flower button, and the instrumented tile tests cover the tile itself.
  - Read-only info sheet wraps its content at ~half screen instead of filling the
    window (`tmp/qa05-smoke/info-sheet-compact.png`) and drag-down from the canvas
    dismisses it from the first gesture (sheet gone afterwards).
  - Import backup dialog shows the two counts and the Import/Replace option cards with
    stock icons (`tmp/qa05-smoke/import-dialog-cards.png`); Cancel leaves the library
    untouched.
  - Library search filters to the typed name (`Chang`), fades/motion unaffected;
    final state: Test keyboard screen with the field focused, IME visible and the
    strip scrolled to end showing the Open Reactum tile
    (`tmp/qa05-smoke/final-state.png`), Reactum default and active, Short, awake.
- **State**: as above; device-side uiautomator dumps removed. Emulator not killed;
  phone untouched.

## 0.6 QA verification pass (emulator-5554, 2027-01-01)

Two-row keyboard boundary on `main` @ `0de6063` plus the release-prep commits that
follow (feature-branch rule docs, version bump, TODO prune, notes/privacy). Run by an
automation agent (adb-driven); `ANDROID_SERIAL=emulator-5554` pinned; the headed
emulator was never restarted; phone untouched. The local `haze-blur` worktree was
not touched.

- **Gates** `./gradlew build :app:lintRelease detekt ktlintCheck`: green on the
  first invocation (no transient KSP/lint race this boundary).
- **Unit tests**: 60 (core 20, app 19, keyboard 21), 0 failures.
- **Instrumented**: `:keyboard:connectedDebugAndroidTest` 47/47 with `app-debug.apk`
  installed; full `:app:connectedDebugAndroidTest` first run FAILED on
  `DebugSeederTest.seedsAssetImagesIdempotently` (`NoSuchElementException` looking up
  the "Doge" row after seeding — state-dependent seeder test on a device carrying the
  previous cycle's seeded library), the single retry was green: 234/234,
  0 failures/errors/skips (aggregate root `tests` attribute cross-checked against
  `<testcase` counts). The connected run uninstalls the target afterwards;
  `app-debug.apk` was reinstalled before the smoke pass.
- **Release artifact** (no publish): `app/build/outputs/apk/release/reactum-0.6.apk`;
  `apksigner verify --print-certs` → `CN=Reactum Release` (not `CN=Android Debug`);
  `aapt2 dump badging` → `versionName='0.6' versionCode='7'`; merged baseline profile
  carries 787 `app/pjb/reactum` rules (> 0). Local SHA-256:
  `dffdc5ddffe7daf0c109b9dc55b995357b1b20cbf63f7d3678fb3528450404b5` (the published
  hash is generated by the release workflow from the tag build).
- **Emulator smoke** (debug build 0.6-dev, seeded 10 demo images via the debug
  switch, Reactum enabled and set as default IME, Rows 2 + Tall):
  - Settings shows the Rows 1/2 control with 2 selected and the preview drawer open
    over two equal rows (`tmp/qa06-smoke/settings-rows2.png`).
  - The live IME renders two equal-height rows, column-major (top→bottom per column),
    full-bleed with the trailing-edge fade (`tmp/qa06-smoke/two-row-tall-ime.png`).
  - At the scroller end the Open Reactum tile sits as the next sequence cell
    (column 5 top, bottom cell empty for the odd count)
    (`tmp/qa06-smoke/two-row-end-tile.png`).
  - The preview sheet's height transitions between row counts: two-row drawer
    (`tmp/qa06-smoke/preview-sheet-two-row.png`), mid-toggle frame already settled
    at one row (`tmp/qa06-smoke/preview-mid-spring.png`, spring shorter than the
    0.4s capture interval), one-row settled
    (`tmp/qa06-smoke/preview-one-row.png`).
  - Final state: Test keyboard screen with the field focused, IME visible showing the
    two equal Tall rows, Rows 2, Reactum default and active, light theme, awake
    (`tmp/qa06-smoke/final-state.png`).
- **State**: as above; device-side uiautomator dumps removed. Emulator not killed;
  phone untouched; `/sdcard/Pictures/ReactumSeeds/` left in place per owner.

## 0.7 QA verification pass (emulator-5554, 2027-01-02)

Glass library chrome plus the Open Reactum tile scaling on `main` @ `c34712e`
(version bump; code identical to `67a2351` + the `haze-blur` merge `799a7da`).
Run by an automation agent (adb-driven); `ANDROID_SERIAL=emulator-5554` pinned; the
emulator was not restarted; phone untouched.

- **Gates** `./gradlew build :app:lintRelease detekt ktlintCheck`: green on the first
  invocation (6m46s).
- **Unit tests**: 65 (core 20, app 19, keyboard 22, keyboard-ui 4), 0 failures. New
  contract: `KeyboardGeometryTest.openTileContentScalesBetweenShortAndTall` (label
  11→16sp, gap 2..4dp, clamp bounds).
- **Instrumented**: `:keyboard:connectedDebugAndroidTest` 48/48 and
  `:app:connectedDebugAndroidTest` 234/234, 0 failures/errors/skips, on the same
  instance. New contract: `KeyboardPanelTest.openAppTileContentScalesWithKeyboardStep`
  (mark stays a square inside the tile, sits above the label, follows the shared font
  helper, fills ≥45% of the tile at Tall). The `:app` run uninstalls the tested APKs;
  `app-debug.apk` was reinstalled before the smoke pass.
- **Release artifact** (no publish): `app/build/outputs/apk/release/reactum-0.7.apk`;
  `apksigner verify --print-certs` → `CN=Reactum Release` (not `CN=Android Debug`);
  `aapt2 dump badging` → `versionName='0.7' versionCode='8'`; merged baseline profile
  carries 787 `app/pjb/reactum` rules (> 0). Local SHA-256:
  `154c3f9117521cf6da480b1086f51b6179882ae4a74cfb02a843252a4fc4848` (the published
  hash is generated by the release workflow from the tag build).
- **Emulator smoke** (debug build 0.7-dev, seeded 10 demo images via the library's
  debug menu, Reactum enabled and set as default IME, light theme):
  - Library top bar shows the manage-tags action icon beside search/settings/debug and
    the full-width chip row without an edge fade; seeded grid
    (`tmp/qa07-smoke/library-seeded.png`, `library-under-glass.png`).
  - Long-pressing a tile raises the multi-select toolbar over the grid with the glass
    chrome ("1 image selected",
    `tmp/qa07-smoke/selection-toolbar-glass.png`).
  - Short step (426dp-wide screen, 72dp tiles): the Open Reactum tile at the strip end
    shows the flower at ~46% of the tile with the label wrapped to two lines at 11sp
    (`tmp/qa07-smoke/short-ime-open-tile.png`).
  - Tall step (168dp tiles): the tile's flower fills ~59% of the square with the label
    on one line at 16sp (`tmp/qa07-smoke/tall-ime-open-tile.png`).
  - Tall + Rows 2: the Open tile sits at the top cell of the last column (even image
    count) with the same scaled mark and label as one row
    (`tmp/qa07-smoke/two-row-tall-ime.png`).
  - Preview drawer at Tall + Rows 2 renders the same scaled tile and column placement
    as the live IME (`tmp/qa07-smoke/preview-two-row-tall.png`).
  - Caveat: the 10 seeded images fit the tall viewport, so the scrolled-under-header
    Haze blur on the library grid could not be re-shot in this pass; grid-header and
    selection-toolbar glass (light, dark, Material You) were verified on the restarted
    emulator during the `haze-blur` branch QA
    (`planning/2026-12-31-haze-blur-research.md`), and the 0.7 smoke re-covers the
    selection-toolbar glass state.
- **State**: app data left seeded with the demo images; keyboard step/Rows reset to
  defaults and the system IME restored to Gboard; device-side uiautomator dumps
  removed. Emulator not killed; phone untouched; `/sdcard/Pictures/ReactumSeeds/` left
  in place per owner.

## 0.7.1 QA verification pass (emulator-5554, 2027-01-02)

Fix-only patch on `main` @ `0acf307` (version bump on top of the
`library-bottom-nav` merge `c385839` and the `settings-rows-spacing` merge
`eb192f0`). Run by an automation agent (adb-driven); `ANDROID_SERIAL=emulator-5554`
pinned; the emulator was not restarted; phone untouched. Per owner directive the
device was switched to dark mode (`cmd uimode night yes`) before the smoke pass and
left in dark mode afterwards; all screenshots render the dark theme (ThemeMode
SYSTEM).

- **Gates** `./gradlew build :app:lintRelease detekt ktlintCheck`: green on the
  first invocation (2m15s).
- **Unit tests**: 65 (core 20, app 19, keyboard 22, keyboard-ui 4), 0 failures.
- **Instrumented**: `:keyboard:connectedDebugAndroidTest` 48/48 and
  `:app:connectedDebugAndroidTest` 236/236, 0 failures/errors/skips, on the same
  instance (234 prior + 2 new). New contracts:
  `LibraryScreenTest.gridCanvasIsFullBleedWhileControlsKeepNavSeat` (grid viewport
  reaches the physical screen bottom; FAB and collapsed preview handle keep their
  nav-bar seat) and `SettingsScreenTest.rowsConnectedGroupUsesConnectedSpaceBetween`
  (Rows seam is the 2dp connected default, ±1px). No flaky reruns needed. The
  `:app` run uninstalls the tested APKs; `app-debug.apk` was reinstalled before the
  smoke pass.
- **Release artifact** (no publish): `app/build/outputs/apk/release/reactum-0.7.1.apk`;
  `apksigner verify --print-certs` → `CN=Reactum Release` (not `CN=Android Debug`);
  `aapt2 dump badging` → `versionName='0.7.1' versionCode='9'`; merged baseline
  profile carries 787 `app/pjb/reactum` rules (> 0). Local SHA-256:
  `ad4b1e51db962f2dff8fa3a2e6f069798a8b91014ce042566286a2aabe52e9d6` (the published
  hash is generated by the release workflow from the tag build).
- **Emulator smoke** (debug build 0.7.1-dev, dark theme, seeded 10 demo images via
  the debug menu, gesture nav, Gboard default IME):
  - Settings → Keyboard Rows renders as one connected pill with the tight 2dp seam
    matching the Theme/Grid columns groups
    (`tmp/qa071-smoke/settings-rows-gesture.png`); the 1↔2 toggle clicks work;
    Rows restored to 1 and the size slider left at its default Medium (step 2).
  - Gesture-mode library at rest (`tmp/qa071-smoke/library-gesture.png`): seeded
    grid under the glass header, FAB and collapsed handle above the gesture pill.
  - 3-button nav mode (`navbar.threebutton` overlay, relaunched app, scrolled to
    the end): the canvas reaches the physical bottom behind the transparent nav
    bar with no dead band, and the last row, FAB, and preview handle clear the
    nav buttons (`tmp/qa071-smoke/library-3button-scrolled.png`; a second capture
    differs only in animated GIF frames, confirming the scroll end). The Rows
    toggle also works in 3-button mode. Gesture nav restored afterwards
    (`navigation_mode` = 2).
- **State**: navigation_mode 2 (gestural); Reactum default IME restored to Gboard
  (`default_input_method` = Gboard LatinIME); `/sdcard/ui.xml` removed; library
  left seeded with the demo images; device left in dark mode per owner directive;
  emulator not killed; phone untouched.
