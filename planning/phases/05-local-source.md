# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Phase 5 — Local source provider (`source/local`)

## Goal

Implement the local image source that bridges the data layer to the `ImageSource` API.

## Steps

- [x] **Step 1 — `LocalLibrarySource.kt`** — `class LocalLibrarySource(private val repo: ImageRepository, private val fileStore: ImageFileStore) : ImageSource`. `id = "local"`, `displayName = "Library"`, `capabilities = setOf(BROWSE, SHOW_TAG_FILTER)`. `search`/`browse` map first emission of `repo.observeAll()` (or filtered) to `SourceResult` with `nextPage = null`. `materialize(item)` returns `fileStore.providerUriFor(item.remoteId)` (`remoteId` carries the on-disk `fileName`). Instantiated in `ReactumApplication` and registered via `ImageSourceRegistry.register()`. Dependencies obtained via service-locator pattern: `Context.imageRepository()` and `Context.imageFileStore()` extension functions on Application context (see `research/service-locator.md`).

- [ ] **Step 2 — ImageLoader singleton** — If any image loading is needed in the source layer, use the singleton `ImageLoader` available via `Context.imageLoader()` extension. The `ImageLoader` is created as a singleton with `applicationContext` and shared across app + IME process boundaries via `SingletonImageLoader.Factory` on the Application class (see `research/coil3-animated.md`).

## Dependencies

- Phase 3: `ImageSource`, `SourceResult`, `SourceImage`, `Capability`
- Phase 4: `ImageRepository`, `ImageFileStore`
- Phase 2: module skeletons (`source/local/build.gradle.kts`)
