# Phase 5 — Local source provider (`source/local`)

## Goal

Implement the local image source that bridges the data layer to the `ImageSource` API.

## Steps

- [ ] **Step 1 — `LocalLibrarySource.kt`** — `class LocalLibrarySource(private val repo: ImageRepository, private val fileStore: ImageFileStore) : ImageSource`. `id = "local"`, `displayName = "Library"`, `capabilities = setOf(BROWSE, SHOW_TAG_FILTER)`. `search`/`browse` map first emission of `repo.observeAll()` (or filtered) to `SourceResult` with `nextPage = null`. `materialize(item)` returns `fileStore.providerUriFor(item.remoteId)` (`remoteId` carries the on-disk `fileName`).

## Dependencies

- Phase 3: `ImageSource`, `SourceResult`, `SourceImage`, `Capability`
- Phase 4: `ImageRepository`, `ImageFileStore`
- Phase 2: module skeletons (`source/local/build.gradle.kts`)
