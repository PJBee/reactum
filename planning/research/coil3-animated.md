# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Coil 3 Animated Image Support

## Dependencies (Gradle)

- `implementation("io.coil-kt.coil3:coil-compose:3.4.0")` — Compose UI integration (uses singleton ImageLoader by default)
- `implementation("io.coil-kt.coil3:coil-network-okhttp:3.4.0")` — Network fetching via OkHttp
- `implementation("io.coil-kt.coil3:coil-gif:3.4.0")` — GIF + animated WebP decoders
- For manual ImageLoader management (DI): use `coil-core` instead of `coil`, and `coil-compose-core` instead of `coil-compose`

## AnimatedImageDecoder / GifDecoder Registration

- **coil-gif is auto-registered** via SPI (auto-added to each ImageLoader's ComponentRegistry) — no manual `.components { ... }` block needed just to enable GIF support.
- **Manual registration** (optional, for API-conditional logic):

```kotlin
val imageLoader = ImageLoader.Builder(context)
    .components {
        if (SDK_INT >= 28) {
            add(AnimatedImageDecoder.Factory())
        } else {
            add(GifDecoder.Factory())
        }
    }
    .build()
```

- `AnimatedImageDecoder.Factory()` — uses Android `ImageDecoder` API (API 28+); faster; also decodes **animated WebP** and animated HEIF sequences.
- `GifDecoder.Factory()` — fallback for API < 28; slower; GIF only.
- No separate animated WebP dependency needed — `AnimatedImageDecoder` handles it on API 28+.
- For API < 28 animated WebP: third-party [`AnimatedWebPDecoder`](https://github.com/skgmn/AnimatedWebPDecoder) (native lib, requires ProGuard rules).
- Coil 3.1.0 changelog: `ImageDecoderDecoder` renamed to `AnimatedImageDecoder`.

## Sharing ImageLoader Across App + IME Process Boundaries

- IME runs in the **same process** as the host app when declared in the same APK (standard for most IMEs).
- Same process = **different Context instances**: app uses `Application`/`Activity` context; IME uses `InputMethodService` context.
- **Recommended approach: singleton ImageLoader with `Application` context.**

Options:

1. **`SingletonImageLoader.setSafe { context -> ... }`** in `Application.onCreate` — Coil handles singleton lifecycle. The context passed is the one from first usage (see gotcha below).
2. **`SingletonImageLoader.Factory` on Application class** — implement `newImageLoader(context)`; use `context.applicationContext` inside to avoid Activity leaks.
3. **`setSingletonImageLoaderFactory { context -> ... }`** — alias for Compose Multiplatform.

```kotlin
class MyApplication : Application(), SingletonImageLoader.Factory {
    override fun newImageLoader(context: Context): ImageLoader {
        return ImageLoader.Builder(context.applicationContext)
            .components {
                if (SDK_INT >= 28) add(AnimatedImageDecoder.Factory())
                else add(GifDecoder.Factory())
            }
            .build()
    }
}
```

- **DI approach**: depend on `coil-core` + `coil-gif`, create `ImageLoader` once with `applicationContext`, inject into both app modules and IME module.
- Both app and IME can call `SingletonImageLoader.get()` to share the same instance.

## Gotchas

- **Memory leak**: `SingletonImageLoader.Factory.newImageLoader`'s `context` param was the first Context used to access the singleton (often an Activity). Lazy init in `ImageLoader.Builder` (e.g. disk cache) captured that Activity context. **Fixed in Coil PR #3246** (use `applicationContext` internally). Still: always use `context.applicationContext` in your factory implementation.
- **IME lifecycle**: `InputMethodService` has its own lifecycle; do not hold ImageLoader references tied to IME view lifecycle. Use `applicationContext`.
- **No separate process**: IME in same-process setup shares the same JVM, memory cache, and disk cache — no cross-process serialization needed.
- **Don't set singleton from library code**: if IME is a library, use `coil-core` and pass ImageLoader manually.
- **Animated image memory**: GIFs/animated WebPs decode each frame to bitmap — higher memory usage than static images. Consider max size constraints.

## Sources

- [Coil 3 Getting Started](https://coil-kt.github.io/coil/getting_started/)
- [Coil 3 GIFs](https://coil-kt.github.io/coil/gifs/)
- [Coil 3 Image Loaders](https://coil-kt.github.io/coil/image_loaders/)
- [Coil GitHub](https://github.com/coil-kt/coil) (v3.4.0, Feb 2026)
- [coil-gif README](https://github.com/coil-kt/coil/blob/main/coil-gif/README.md)
- [Coil Changelog](https://coil-kt.github.io/coil/changelog/)
- [Issue #3213: SingletonImageLoader.Factory context leak](https://github.com/coil-kt/coil/issues/3213)
- [PR #3246: Use applicationContext for Singleton Image Loader](https://github.com/coil-kt/coil/pull/3246)
- [AnimatedWebPDecoder (third-party, API < 28)](https://github.com/skgmn/AnimatedWebPDecoder)
