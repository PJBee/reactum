# Play Store Listing — Reactum

**Status: DRAFT — owner must review before Play submission.** Copy drafted 2026-12-26
from `PRODUCT.md` and the shipped UI; nothing here is fabricated (no testimonials,
case studies, or press exist per `PRODUCT.md`).

## App name

**Reactum** (fits Play's 30-char limit)

## Short description (80 chars max)

Draft (42 chars):

> When words aren't enough, drop a reaction.

Alternates:

- (55) "Type with pictures: your image library on the keyboard."
- (55) "Your memes, one tap away on a private offline keyboard."

## Full description (4000 chars max)

Draft:

> When words aren't enough, drop a reaction. Reactum is an image keyboard: pick a
> picture from your library and drop it straight into any app: chats, comments, docs,
> anywhere you type. Build a personal library of
> memes, reactions, and pictures, and insert them wherever you type.
>
> **Your library, your images**
> Import images from your photo library or share them in from any app. Name them,
> tag them, and drag to reorder. The grid you arrange is the grid the keyboard shows.
>
> **Insertion that respects the field**
> Reactum uses Android's Commit Content API where the field accepts images, and falls
> back to a one-tap clipboard paste elsewhere. Password fields are detected and the
> grid disables itself: no surprises, no crashes.
>
> **Private by construction**
> No account. No ads. No analytics. Reactum has no internet permission at all: your
> images live in app-private storage on your device and are shared only with the app
> you're typing into.
>
> **Yours, open source**
> Reactum is free and open source under the GNU GPLv3.
>
> Requires Android 12 or newer.

## Category

- Primary: **Tools** (Play lists Keyboard apps under Tools).
- Tags: keyboard, stickers, memes, reaction.

## Content rating

IARC questionnaire: no user-generated content shown by the app itself (the library is
the user's own imported images), no ads, no sharing features beyond standard Android
share targets, no location. Expected rating: **Everyone / 3+**. Form note: the app
*displays* arbitrary user-imported images, but locally stored user content is not
"user-generated content" for rating purposes; answer "No" to UGC questions with that
reasoning if asked.

## Data safety form (pre-filled from docs/privacy-policy.md)

| Question | Answer | Basis |
|---|---|---|
| Does your app collect or share any user data? | **No** | No INTERNET permission; no SDKs; verified in manifest + source 2026-12-26 |
| Encrypted in transit? | N/A — no data leaves the device | — |
| Account deletion offered? | N/A — no accounts | — |
| IME / sensitive-input declaration | Play requires extra review for input methods: state that text is processed locally only, nothing is transmitted, and the grid disables in secure fields | manifest; `InsertionController` behavior |

Play's input-method review checklist will also ask about Commit Content usage —
answer: used only to insert user-selected images into the focused field; no text
exfiltration.

## Screenshots (Play needs ≥2 phone shots; 8–10 max)

Map to what exists in the app today (real device captures pending — see
`docs/device-verification.md` for the run that produces them):

1. Keyboard grid active in a compose field (hero shot — needs a real insertion run).
2. Companion app library grid (tag chips: All / GIF / Classic / Meme / Reaction visible).
3. Image editor sheet (name + tags).
4. Tag manager or search/filter state.
5. Import flow (photo picker multi-select).
6. Clipboard-fallback prompt ("Image copied — long-press the field and tap Paste.").
7. Disabled state in a password field (optional).

Also prepare: feature graphic (1024×500), app icon (512×512 — `ic_launcher` exists),
privacy policy URL (publish `docs/privacy-policy.md` after owner review).

## Open items for the owner

- [ ] Review/edit all copy above.
- [ ] Support contact email (required by Play; also referenced by the privacy policy).
- [ ] Decide beta channel (sideload debug build) vs direct Play release — affects
      whether this listing is needed now.
- [ ] Actual screenshot capture on a device.