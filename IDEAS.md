# IDEAS

- Content-hash dedupe on import (decide: which copy keeps tags/order)
- Bulk tagging / bulk move in multi-select
- Multi-tag filtering (AND/OR) in app and keyboard
- Accent color selection (Morphe-style) — partially landed 2026-12-26: brand palette P1 Terracotta is the default with a Material You ("Wallpaper colors") opt-in; still deferred: letting the user *pick* among palettes (P2–P5 or custom accent). Open question: picker surface (Settings row vs onboarding) and whether custom accents need contrast verification per pick.
- Remote image sources behind the ImageSource contract: Tenor, Giphy, Unsplash
- Image-mode vs text-mode IME subtype
- Vertical/expand-sheet keyboard layout: revisit if per-tag counts grow past ~20 or flick-hunting appears in use (the old `KeyboardGridLayout` seam was deleted 2026-12-28 — re-add deliberately with the settled two-row design; the strip is the shipping default)
- Optional integrations: Ktor (networking), Haze (blur polish), Firebase
- Short-video reactions: import short videos (with audio) into the library and insert into apps as reactions. Open question: insertion path (Commit Content video MIME vs clipboard/file-URI paste fallback), size/duration/codec limits for import and preview, and whether the keyboard grid shows muted autoplay thumbnails or static posters.
- Import downsizing + max image size setting: shrink imported photos (dimension cap and/or re-encode/compress) and add a Settings control for the maximum image size accepted at import (distinct from the hard safety reject caps). Open question: sizing unit presented to users (longest edge / megapixels vs MB), default value, whether re-encoding breaks animated GIF/WebP, and whether over-limit imports are rejected or auto-downscaled.
- Play Store release: first version targets FOSS distribution only (APK/sideload/F-Droid); Play Store release comes later. Open question: Play readiness scope — dataExtractionRules for allowBackup, versionCode policy, store listing/privacy assets.
- Library backup & restore: export the whole library (images + Room DB metadata/tags/order + DataStore settings) as one ZIP via SAF (user picks destination — local, Drive, Nextcloud) and restore with validation; Auto Backup/dataExtractionRules as optional complement for Google-account devices (25 MB/app cap, excludes large libraries). Open questions: DB snapshot method (VACUUM INTO vs WAL-safe close), replace-vs-merge semantics (content-hash dedupe?), schema-version manifest, optional encryption.
- Remaining Compose screen splits (L7 leftovers): screen-level LongMethod/CyclomaticComplexMethod suppressions in SettingsScreen, LibraryScreen, TagManagerScreen, ImageEditorSheet, KeyboardPanel plus LibraryGrid/ManualTagRow/KeyboardActionRow — extract sub-sections per-touch when a feature next touches that screen; splitting now would thread many state holders for no behavior gain.
