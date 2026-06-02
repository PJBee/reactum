# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Reactum — Wishlist

Items deferred from the v1 plan ([reactum-brainstorm-v1.md](reactum-brainstorm-v1.md)). Captured here so they don't clutter the v1 doc but aren't lost. Each is open-ended; revisit once v1 ships.

- **Per-image captions or alt text** inserted alongside the image (e.g. for accessibility, or as a separate text payload via `commitText` after `commitContent`).
- **Cloud sync / backup** of the image library and tag set across devices.
- **Search box for the local library** — currently search is only meaningful for remote sources; users with large libraries may want text search across `displayName` and tag names.
- **Remote provider implementations** (Tenor, Giphy, Unsplash) and any provider-specific settings UI (API keys, content filters, region).
- **Plugin-as-separate-APK distribution model** — FlorisBoard-style extension discovery via `PackageManager.queryIntentServices()` so third parties can ship sources without modifying the host app. The `source/api` interface is already URI-based to keep the IPC boundary trivial when this is added.
