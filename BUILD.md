# Building Reactum

You need JDK 17 and the Android SDK.

## Debug build

```bash
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It doesn't need a signing key.

Debug builds have a **Seed demo images** switch in Settings, which fills the library with sample images.

## Release build

1. Copy `keystore.properties.example` to `keystore.properties` and fill in your signing key details.
2. Run:

   ```bash
   ./gradlew :app:assembleRelease
   ```

Without a keystore, release builds fail, and so does `./gradlew build`. To test a release build without one, sign it with the debug key:

```bash
./gradlew :app:assembleRelease -PallowDebugSignedRelease=true
```

## Checks

Run these before sending a change:

```bash
./gradlew ktlintCheck detekt test
```

`./gradlew ktlintFormat` fixes most formatting errors.

## Project layout

- `:app`: the Reactum app. It includes the keyboard, so there is one APK.
- `:keyboard`: the keyboard service.
- `:keyboard-ui`: the keyboard's interface, also used for the preview in the app.
- `:core`: shared models, with no Android code.

The [implementation plan](planning/implementation-plan.md) covers the architecture, and the [UI design guide](docs/ui-design.md) covers the interface.
