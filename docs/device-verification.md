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
