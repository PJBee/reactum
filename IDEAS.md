# IDEAS

- Content-hash dedupe on import (decide: which copy keeps tags/order)
- Bulk tagging / bulk move in multi-select
- Multi-tag filtering (AND/OR) in app and keyboard
- Accent color selection (Morphe-style) — partially landed 2026-12-26: brand palette P1 Terracotta is the default with a Material You ("Wallpaper colors") opt-in; still deferred: letting the user *pick* among palettes (P2–P5 or custom accent). Open question: picker surface (Settings row vs onboarding) and whether custom accents need contrast verification per pick.
- Remote image sources behind the ImageSource contract: Tenor, Giphy, Unsplash
- Image-mode vs text-mode IME subtype
- Vertical/expand-sheet keyboard layout: revisit if per-tag counts grow past ~20 or flick-hunting appears in use (seam: KeyboardGridLayout; strip is the shipping default)
- Optional integrations: Ktor (networking), Haze (blur polish), Firebase
- Short-video reactions: import short videos (with audio) into the library and insert into apps as reactions. Open question: insertion path (Commit Content video MIME vs clipboard/file-URI paste fallback), size/duration/codec limits for import and preview, and whether the keyboard grid shows muted autoplay thumbnails or static posters.