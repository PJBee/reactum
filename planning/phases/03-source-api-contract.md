# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Phase 3 — Source API contract

## Goal

Pulled out first so `source/local` can implement against it and `lib/compose` widgets can take `SourceImage`.

## Steps

- [x] **Step 1 — `source/api/.../Capability.kt`** — `enum class Capability { SEARCH, BROWSE, SHOW_TAG_FILTER }`.
- [x] **Step 2 — `source/api/.../SourceImage.kt`** — `data class SourceImage(sourceId: String, remoteId: String, previewUri: Uri, mimeType: String, attribution: String? = null)`. Note: `SourceImage` does NOT need `@Serializable` — it is a data transfer object for the source API, not used in navigation routes.
- [x] **Step 3 — `source/api/.../SourceResult.kt`** — `data class SourceResult(items: List<SourceImage>, nextPage: Int?)`.
- [x] **Step 4 — `source/api/.../ImageSource.kt`** — interface per brainstorm. Replace `icon: ImageVector?` with `@DrawableRes iconRes: Int?` to keep `source/api` Compose-free. Methods: `id`, `displayName`, `iconRes`, `capabilities`, `suspend search(query: String, page: Int = 0): SourceResult`, `suspend browse(page: Int = 0)` default `= search("", page)`, `suspend materialize(item: SourceImage): Uri`.
- [x] **Step 5 — `source/api/.../ImageSourceRegistry.kt`** — class holding `MutableStateFlow<List<ImageSource>>`. Methods: `register(source)`, `sources: StateFlow<List<ImageSource>>`, `get(id: String): ImageSource?`. Note: `ImageSourceRegistry` is registered in `ReactumApplication` and accessed via `Context.imageSourceRegistry()` extension — service-locator pattern confirmed by research.

## Dependencies

- Phase 0: research (no direct dependencies on research files, but informed by them)
- Phase 2: module skeletons (namespace, build.gradle.kts)
