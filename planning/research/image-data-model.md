# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Image Data Model

> Plain-language description of how images and their associated data are stored in the user's library.

## Overview

The library is backed by a Room database with three entities: `Image`, `Tag`, and `ImageTagCrossRef`. The many-to-many relationship between images and tags lets users label images with one or more tags, and a tag can apply to many images.

## `Image` — the core record

Each row in the `image` table represents one imported picture:

| Column | Type | Description |
|--------|------|-------------|
| `id` | `Long` (auto-increment primary key) | Unique database identifier |
| `fileName` | `String` | Actual file name on disk (e.g. `IMG_001.jpg`) |
| `displayName` | `String` | Human-readable name the user can set (e.g. "Beach vacation") |
| `importedAt` | `Long` | Unix timestamp of when the image was imported |
| `sortOrder` | `Int` | Integer controlling display order in the library (ascending) |
| `width` | `Int` | Pixel width of the image |
| `height` | `Int` | Pixel height of the image |
| `mimeType` | `String` | MIME type (e.g. `image/jpeg`, `image/png`) |

## `Tag` — labels

Each row in the `tag` table represents a label:

| Column | Type | Description |
|--------|------|-------------|
| `id` | `Long` (auto-increment primary key) | Unique database identifier |
| `name` | `String` | Tag name (e.g. "Vacation", "Family") — **unique**, no duplicates allowed |
| `color` | `Int?` | Optional color code for visual display in the UI |

## `ImageTagCrossRef` — the junction table

The `image_tag` table links images to tags:

| Column | Type | Description |
|--------|------|-------------|
| `imageId` | `Long` | Foreign key → `Image.id` (cascade delete) |
| `tagId` | `Long` | Foreign key → `Tag.id` (cascade delete) |

Both columns form the composite primary key. If an image is deleted, all its cross-references are automatically removed (and vice versa for tags).

## `ImageWithTags` — the fetched model

Room provides a `@Relation` model that fetches an `Image` together with all its `Tag` objects in a single query. This is the primary read model used by the repository and UI layers.

## How data flows across layers

```
Image (Room entity)
  │
  ├─────◄── ImageTagCrossRef ───► Tag
  │
  └──► ImageWithTags (Image + List<Tag>, fetched together)
         │
         ├─ maps to → SourceImage (source:api model for imports)
         └─ maps to → ImageUiModel (lib:compose model for display)
```

| Layer | Model | Purpose |
|-------|-------|---------|
| **Data** (`lib:data`) | `Image`, `Tag`, `ImageTagCrossRef`, `ImageWithTags` | Room persistence |
| **API** (`source:api`) | `SourceImage` | Lightweight model (`sourceId`, `remoteId`, `previewUri`, `mimeType`, optional `attribution`) used by `ImageBrowser` |
| **UI** (`lib:compose`) | `ImageUiModel` | Minimal model for display: `id`, `fileName`, `displayName`, `sortOrder`, `tags: List<TagUiModel>` — intentionally omits `importedAt`, `width`, `height`, `mimeType` |

## Key operations

- **Import**: File is copied to app storage, metadata decoded, `Image` row created, tags assigned.
- **Rename**: Updates `displayName` only.
- **Delete**: Removes the file from storage and the database row (cascade removes cross-refs).
- **Reorder**: Recomputes `sortOrder` values for affected images.
- **Tag management**: Bulk-add tags, remove tags, rename tags, delete tags (cascade removes cross-refs).
