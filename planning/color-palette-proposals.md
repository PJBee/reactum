# Color palette proposals — brand-anchored accents for Reactum

Status: **IMPLEMENTED 2026-12-26 — P1 · 蘇芳香 Terracotta is the shipped brand default** (static
`BrandPalette` in `:keyboard-ui`, hexes in `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/BrandPalette.kt`);
Material You dynamic color remains a user opt-in ("Wallpaper colors" setting, default OFF). P2–P5
below stay proposals; swapping to one later = replacing the hexes in that one file (§6).
Author: 2026-12-26. Builds directly on the shipped variant-C treatment
(`planning/color-contrast-spec.md` §2/§5, `docs/ui-design.md` §5): the surface *structure*
(page `surfaceContainer`, cards `surfaceBright`, accent fills + weight-500 emphasized titles)
is fixed; only the *hue story* changes. Look at `tmp/palette-proposals.html` (self-contained
mockup, light + dark per palette) before reading the tables.

Motivation: the app ships Material You dynamic color (`Theme.kt` → `dynamicLight/DarkColorScheme`),
so on most devices the UI wears whatever hue the wallpaper produces — competent but generic, and
nothing connects it to the brand mark. These palettes anchor the accent hues on the launcher icon
and keep the variant-C tonal-surface structure intact.

## 1. Colors measured from the logo

K-means over opaque pixels of `app/src/main/res/mipmap-xxxhdpi/ic_launcher.png` and
`ic_launcher_foreground.png` (script: `tmp/extract-logo.py`):

| Cluster | Hex | Share (fg icon) | HSL | Role in the mark |
|---|---|---|---|---|
| Salmon ground | `#d98d7d` / `#df9a8b` / `#e29f90` | ~63% | H≈10°, S≈25%, L≈70% | circular ground behind petals |
| Bright mid rose | `#a95352` | 9% | H≈1°, S≈34%, L≈49% | secondary petal layer |
| Mid rose | `#9d4d4b` / `#874543` | ~21% | H≈1°, S≈29%, L≈45% | secondary petal layer (darker) |
| Burgundy | `#4e2020` / `#471c1c` / `#532323` | ~30% | H≈0°, S≈12%, L≈22% | foreground petals |

Seed hues used below: **rose `#9d4d4b`**, **burgundy `#4e2020`**, **bright rose `#a95352`**,
**salmon `#d98d7d`** (salmon becomes the tertiary/coral accent rather than a seed, since a 70%-lightness
ground can't carry 4.5:1 text roles as a primary).

### Traditional-color and book lineage

Two lineages were checked against the measured seeds (full workup: `tmp/nihon-iro-research.md`,
2026-12-26; RGB Euclidean distance d, 0–255 channels). **Caveat up front: no source here has
canonical hexes** — Wada's book has no printed hex values, and every online hex (nipponcolors,
和色大辞典, dictionaryofcolorcombinations.com) is a secondary digitization of printed swatches;
single-digit differences are noise. Treat all hexes below as approximate (±).

**Traditional 日本伝統色 charts match the logo almost exactly** (和色大辞典 / nipponcolors /
Wikipedia cross-checked):

- 葡萄茶 (ebicha) ≈ #6C2C2F ± — d=3.2 to the petals' lighter burgundy `#6B2F2F`; near-perfect.
- 洗朱 (araso-aka) ≈ #D0826C ± — d=10.0 to the salmon ground (sources disagree; nipponcolors'
  #FB966E is a bright orange — the 和色大辞典/Wikipedia value is the credible one).
- 蘇芳香 (sokōkō) ≈ #A96360 ± — d=10.9 to the mid rose `#A85A5A`.
- 浅葱 (asagi) ≈ #00a3af ± — pale blue-green; used only as P4's cool-complement tertiary (derived,
  not in the logo).

Traditional green candidates for P5 (和色大辞典 charts, digitized via colordic.org — same ± caveat):
- 木賊色 (tokusa-iro) ≈ #3b7960 ± and 千歳緑 (chitose-midori) ≈ #316745 ± — deep muted
-  herb/pine greens; 深川鼠 (fukagawa-nezumi) ≈ #97a791 ± supplies the green-gray surface tint;
- 青竹色 (aotake-iro) ≈ #7ebeab ± is the pale sage-blue-green lineage the P5 tertiary descends from,
- 岩井茶 (iwai-cha) ≈ #6b6f59 ± the gray-olive family the secondary sits in (d≈29 to it).

**Wada Sanzō's 『配色総鑑』 (1933–34; English *A Dictionary of Color Combinations*, Seigensha 2010;
348 combinations / 159 colors)** matches only loosely-to-credibly: Ochre Red #AB544D is a strong
match for the mid rose (d=14.6), Ochraceous Salmon #D8A37B approximates the ground (d=27.7), but
the burgundy matches nothing well (nearest: Hay's Russet #793327, d=16.6). Since the traditional
charts hit the burgundy and salmon almost exactly while the book doesn't, **the logo most likely
descends from the traditional-chart lineage rather than from Wada's book** — Wada entries are cited
as book-adjacent context, not as claimed sources. Each palette is named for the traditional color
closest to its anchor.

## 2. Method

- `material-color-utilities` (pip 0.2.6) turned out to be a broken pybind build — variant and source
  arguments are silently ignored and every scheme comes out the same grayish-red — so ramps are
  **hand-built in OKLCH** (Ottosson OKLab → sRGB with chroma reduction to fit gamut; script
  `tmp/make-palettes.py`). Token lightness ladder follows M3 conventions: light primary ≈ L0.45,
  containers ≈ L0.90, dark primary ≈ L0.80–0.82, dark page ≈ L0.28; surfaces tinted per direction
  (warm salmon-gray, warm gray, cream, cool gray, green-gray) instead of M3's default mauve.
- Every hue and chroma derives from the measured seeds above; nothing is picked by eye.
- All 110 contrast checks (§4) pass on generated values — no token was hand-tuned around a failure,
  with one exception: P3's dark primary was re-hued from pink (hue 32 at high chroma falls pink in
  OKLCH) to coral (hue 45) so the "sunset" stays warm at night.

## 3. The five palettes

Token tables are light/dark pairs; roles not listed (`error*`, `inverse*`, `scrim`) follow the
generator's defaults and are not used by variant-C screens. Seeds and traditional names in §1.
**Preview caveat (matters for P4 especially):** accent colors like the tertiary only *paint*
when the role is used — smart chips take their tertiary fill **only while selected** (variant-C
§2: unselected chips are neutral outline chips). A screenshot with just "All" selected shows no
teal/salmon at all and makes a duotone palette look flat; preview captures must have one smart
chip selected. The mockup below renders a selected smart chip for that reason.

### P1 · 蘇芳香 Terracotta — seed `#9d4d4b` (蘇芳香 ≈ #A96360 ±, d=10.9; Wada-adjacent Ochre Red #AB544D), salmon-tinted light surfaces / true-neutral dark

The closest read of the mark: burgundy-rose primary off the petals, salmon-warm page, coral-salmon
tertiary for smart chips. Light surfaces keep the warm salmon-gray tint; the **dark ramp was
neutralized 2026-12-26 on user approval of the same treatment shipped for P5**: OKLCH chroma 0.0,
pure grays (rendered pixels exactly R=G=B; M3-neutral style), with the terracotta warmth living
entirely in the accents. **Feel:** the app finally looks like its icon — warm, earthy, immediately
recognizable by day; at night the pure-gray surfaces let the rose and salmon accents read richer,
the same clean-dark finish P5 proved on-device.

| Token | Light | Dark |
|---|---|---|
| `primary` | #863b31 | #f9afa2 |
| `on_primary` | #fffbfa | #3e0100 |
| `primary_container` | #ffd2ca | #6e342c |
| `on_primary_container` | #5d1d15 | #fddcd6 |
| `secondary` | #7a524b | #d9b4ad |
| `on_secondary` | #fffbfa | #291714 |
| `secondary_container` | #f7dad5 | #553b36 |
| `on_secondary_container` | #492924 | #ecd9d5 |
| `tertiary` | #c18154 | #e5a880 |
| `on_tertiary` | #211201 | #23140a |
| `tertiary_container` | #f9d6bf | #5f371b |
| `on_tertiary_container` | #542800 | #f4d8c5 |
| `surface` | #fff8f7 | #1f1f1f |
| `surface_container_low` | #fbefec | #242424 |
| `surface_container` (page) | #f1e5e2 | #292929 |
| `surface_container_high` | #e7dbd9 | #303030 |
| `surface_container_highest` | #e1d4d2 | #353535 |
| `surface_bright` (cards) | #ffffff | #3a3a3a |
| `surface_dim` | #dacecc | #0f0f0f |
| `surface_variant` | #eadedc | #2b2b2b |
| `on_surface` | #231715 | #ece2e0 |
| `on_surface_variant` | #655350 | #c1b0ad |
| `outline` | #7d6d6b | #92827f |
| `outline_variant` | #c1b4b2 | #5d5250 |

### P2 · 葡萄茶 Rosewood — seed `#4e2020` (葡萄茶 ≈ #6C2C2F ±, d=3.2 to the petals' lighter burgundy)

Deeper and quieter: near-neutral warm-gray surfaces, one low-chroma rosewood accent, tertiary nearly
merges with secondary. **Feel:** a photo library app that gets out of the way; the accent whispers,
grid thumbnails carry the color. The safest "premium" option.

| Token | Light | Dark |
|---|---|---|
| `primary` | #744842 | #e4b8b1 |
| `on_primary` | #fffbfa | #331512 |
| `primary_container` | #f4d6d2 | #603d39 |
| `on_primary_container` | #4e2a25 | #f5dfdb |
| `secondary` | #705653 | #cfb7b4 |
| `on_secondary` | #fffbfa | #291714 |
| `secondary_container` | #efdcda | #4f3e3b |
| `on_secondary_container` | #422d2a | #e7dbd9 |
| `tertiary` | #805753 | #d6aca8 |
| `on_tertiary` | #fffbfa | #251311 |
| `tertiary_container` | #f0d7d5 | #553a38 |
| `on_tertiary_container` | #4c2b28 | #ecd9d7 |
| `surface` | #fef9f7 | #221e1d |
| `surface_container_low` | #f6f0ef | #272322 |
| `surface_container` (page) | #ece6e5 | #2c2827 |
| `surface_container_high` | #e2dddb | #332f2e |
| `surface_container_highest` | #dbd6d5 | #383433 |
| `surface_bright` (cards) | #ffffff | #3e3938 |
| `surface_dim` | #d5d0ce | #120f0e |
| `surface_variant` | #e5e0df | #2e2a29 |
| `on_surface` | #1a1413 | #e6dfde |
| `on_surface_variant` | #635855 | #b8afac |
| `outline` | #7d726f | #8f8380 |
| `outline_variant` | #c1b8b6 | #58514f |

### P3 · 洗朱 Sunset — seed `#a95352`, tertiary from the 洗朱 ≈ #D0826C ± salmon ground

The boldest: saturated poppy-red primary, burnt-orange smart chips (the salmon ground pushed to a
usable accent chroma), cream-warm page. **Feel:** high energy, deliberately "designed" — the
furthest from a stock Material theme, and the one most likely to read as a opinionated product
rather than a default.

| Token | Light | Dark |
|---|---|---|
| `primary` | #992511 | #faa680 |
| `on_primary` | #fffbfa | #381700 |
| `primary_container` | #fed3c9 | #7d2517 |
| `on_primary_container` | #670c00 | #ffdbd4 |
| `secondary` | #854c41 | #e4afa4 |
| `on_secondary` | #fffbfa | #291714 |
| `secondary_container` | #fdd8d0 | #5d372f |
| `on_secondary_container` | #51231a | #f3d7d1 |
| `tertiary` | #ce631f | #ff9a64 |
| `on_tertiary` | #211201 | #24140c |
| `tertiary_container` | #ffd4be | #6a2f01 |
| `on_tertiary_container` | #592300 | #fed4bf |
| `surface` | #fff9f6 | #271d18 |
| `surface_container_low` | #fdeee8 | #2c211d |
| `surface_container` (page) | #f3e4de | #312622 |
| `surface_container_high` | #e9dbd4 | #382e29 |
| `surface_container_highest` | #e2d4ce | #3e332e |
| `surface_bright` (cards) | #ffffff | #433833 |
| `surface_dim` | #dccec7 | #160d01 |
| `surface_variant` | #ecded8 | #332924 |
| `on_surface` | #291c15 | #f1e5e0 |
| `on_surface_variant` | #645048 | #c6b3aa |
| `outline` | #7e6a60 | #97857d |
| `outline_variant` | #c0b1aa | #5f524c |

### P4 · 浅葱 Duotone — seed `#4e2020` (葡萄茶 line) + 浅葱 ≈ #00a3af ± teal complement

Burgundy primary against a 浅葱-style teal tertiary (logo hue + 180°) on cool gray surfaces; the
cool neutrals make the warm burgundy read richer. **Feel:** editorial, slightly unexpected — smart
chips pop blue-green against all the warm chrome. The risk: the teal is *derived*, not in the logo,
so brand fidelity is the weakest of the four.

| Token | Light | Dark |
|---|---|---|
| `primary` | #7e413a | #f0b3aa |
| `on_primary` | #fffbfa | #390f0c |
| `primary_container` | #fcd3cd | #683933 |
| `on_primary_container` | #56241e | #fbddd8 |
| `secondary` | #75544f | #d4b6b1 |
| `on_secondary` | #fffbfa | #291714 |
| `secondary_container` | #f3dbd7 | #523c39 |
| `on_secondary_container` | #452b27 | #eadad7 |
| `tertiary` | #357d8d | #84c3d2 |
| `on_tertiary` | #f7fdff | #001c21 |
| `tertiary_container` | #c3e5ee | #1b4954 |
| `on_tertiary_container` | #013c47 | #c9e4eb |
| `surface` | #f8fafe | #1e1f22 |
| `surface_container_low` | #f0f2f5 | #232426 |
| `surface_container` (page) | #e6e8eb | #27292b |
| `surface_container_high` | #dcdee1 | #2f3033 |
| `surface_container_highest` | #d5d7db | #343538 |
| `surface_bright` (cards) | #ffffff | #393b3d |
| `surface_dim` | #cfd1d4 | #0e0f12 |
| `surface_variant` | #dfe1e5 | #2a2b2e |
| `on_surface` | #15181e | #e1e5ea |
| `on_surface_variant` | #535861 | #adb1b9 |
| `outline` | #6c727b | #81868f |
| `outline_variant` | #b4b8be | #4f5358 |

*Capture note (learned the hard way): the first P4 preview shot showed no teal because only the
ordinary "All" chip was selected — the teal tertiary exists solely on a selected smart chip.
All P4 previews were re-taken with a smart chip selected (`tmp/previews/P4-smartsel-*.png`).*

### P5 · 木賊 Moss — seed 木賊色 ≈ #3b7960 ± (千歳緑 ≈ #316745 ± family), sage tertiary (青竹色 lineage), 深川鼠-tinted light surfaces / true-neutral dark

The requested "green that goes with the logo": green sits at the complement pole of the mark's
rose hue (~30° → ~155° OKLCH), held low-chroma so it reads deep moss/pine rather than Christmas.
Retuned 2026-12-26 on user feedback ("I don't like the amount of red left into P5") — this is now
a *genuinely* green palette: the salmon smart-chip accent is gone, replaced by a light
sage/eucalyptus tertiary (#58a484, 青竹色 ≈ #7ebeab ± lineage lightened toward 木賊) that stays
distinct from the deep-moss primary by *lightness* rather than hue; the secondary moved from warm
rose-gray to a neutral gray-green (岩井茶 family, hue 155 chroma 0.030); dark `on_secondary`
followed so no warm-brown text lingers. Light surfaces keep their 深川鼠 green-gray whisper
(approved on-device); the dark ramp was neutralized in a second same-day pass after the first dark
build read green/murky on the emulator — but a third same-day user pass found the residual
chroma-0.004 warm hue still read brownish on screen, so dark surfaces are now **true neutral**:
OKLCH chroma 0.0, pure grays (rendered pixels are exactly R=G=B; M3 neutral style) and the green
lives entirely in the accents.
**Feel:** calm, botanical, garden-shade — a monochrome-green field where the sage smart chips read
as the *young* green against the primary's *deep* green; the most distinct-from-dynamic option
after P4, and the one with zero warm residue.

| Token | Light | Dark |
|---|---|---|
| `primary` | #386046 | #aacfb5 |
| `on_primary` | #f7fef9 | #012614 |
| `primary_container` | #cde5d4 | #31503c |
| `on_primary_container` | #1b3e29 | #d8eadd |
| `secondary` | #516356 | #b2c3b7 |
| `on_secondary` | #f7fef9 | #112117 |
| `secondary_container` | #d8e5dc | #3a463d |
| `on_secondary_container` | #28372d | #d8e0da |
| `tertiary` | #58a484 | #85c8ab |
| `on_tertiary` | #011a13 | #011d15 |
| `tertiary_container` | #c3e8d7 | #1b4d3a |
| `on_tertiary_container` | #00402d | #c9e6d8 |
| `surface` | #f6fcf8 | #1f1f1f |
| `surface_container_low` | #eef3ef | #242424 |
| `surface_container` (page) | #e4e9e5 | #292929 |
| `surface_container_high` | #dae0dc | #303030 |
| `surface_container_highest` | #d4d9d5 | #353535 |
| `surface_bright` (cards) | #ffffff | #3a3a3a |
| `surface_dim` | #cdd3cf | #0f0f0f |
| `surface_variant` | #dde3df | #2b2b2b |
| `on_surface` | #121814 | #dce3de |
| `on_surface_variant` | #4e5851 | #aab4ad |
| `outline` | #68726b | #7c867f |
| `outline_variant` | #afb7b1 | #4e5550 |

## 4. Contrast verification (variant-C critical pairs)

`tmp/contrast.py` (WCAG 2.x) over every palette, light **and** dark, from
`tmp/make-palettes.py` — **110/110 pass**, no misses, no token patched after a failure (the one
pre-verification change, P3 dark primary hue, is noted in §2). Needed: 4.5 text, 3 large/non-text
(spec §5). Minima across palettes:

| Pairing | Need | Light min | Dark min | Verdict |
|---|---|---|---|---|
| `onSurface` / `surfaceBright` (card text) | 4.5 | 16.52 | 8.65 | pass |
| `onSurfaceVariant` / `surfaceBright` (supporting) | 4.5 | 6.87 | **5.23** | pass (dark tightest — same watch-item as spec §11) |
| `primary` / page (label, chip fill) | 3 | 5.83 | 7.57 | pass |
| `onPrimary` / `primary` (chip, FAB) | 4.5 | 7.00 | 8.39 | pass |
| `onTertiary` / `tertiary` (smart chip) | 4.5 | **4.58** | 8.52 | pass (P4 light tightest; P5's sage chip is 6.09) |
| `onPrimaryContainer` / `primaryContainer` (banner) | 4.5 | 8.91 | 7.14 | pass |
| `outline` / page (chip border, spec §4.10) | 3 | 3.77 | 3.86 | pass |
| `onSurfaceVariant` / page (unselected chip) | 4.5 | 5.57 | 6.78 | pass |
| `onSecondaryContainer` / `secondaryContainer` (toggle) | 4.5 | 9.65 | 7.34 | pass |
| `primary` / `primaryContainer` (banner CTA) | 3 | 5.38 | 5.04 | pass |

Full per-palette rows: `tmp/palettes.json` (`checks`). Dark supporting text stays the binding
constraint (5.23–5.63) exactly as in the dynamic-color spec §11 — if a future tweak drops it, raise
`on_surface_variant`, don't change the card role.

## 5. Tradeoffs vs dynamic color

- **Brand consistency vs wallpaper personalization.** Dynamic color makes every device match its
  owner's wallpaper — a real delight feature, and the reason `Theme.kt` ships it. Brand palettes give
  one recognizable identity everywhere (and survive screenshot/marketing/store listings, where
  dynamic color looks random). They are not mutually exclusive: the natural end state is the
  **accent-picker idea already deferred in `IDEAS.md`** ("Accent color selection (Morphe-style)")
  extended to **Brand (P1–P5, user's pick) vs Wallpaper (today's dynamic) vs Auto** — described here,
  *not* implemented, and no `IDEAS.md` change is proposed by this doc.
- **Cost of leaving dynamic:** no wallpaper re-theming on API 31+; every future hue change is a
  deliberate design act (good for brand, worse for novelty). Contrast guarantees get *stronger* —
  static tokens are verified once (§4) instead of re-risked per wallpaper.
- **Between the five:** P1 is the safest brand read; P2 the quietest; P3 the loudest; P4 the most
  experimental; P5 the most complete — a full monochrome-green alternate hue story with zero warm
  residue (retuned 2026-12-26; the earlier salmon tertiary was removed on user feedback).
  All five keep the variant-C structure, so switching palettes is a token swap, not a redesign.

## 6. Integration notes (for whoever implements the user's pick)

> **LANDED 2026-12-26 (P1):** implemented as sketched below, with two deviations — the palette
> file lives in `:keyboard-ui` (`BrandPalette.kt`, so `:keyboard`/the IME share the tokens without
> depending on `:app`), and the setting is a boolean Material You opt-in ("Wallpaper colors",
> default OFF = brand) rather than a P1–P5 picker; the picker stays deferred (`IDEAS.md`).
> Swapping P1 → P2–P5 later: replace the hexes in
> `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/BrandPalette.kt` with that palette's
> `tmp/palettes.json` table (light/dark blocks map 1:1 to `lightColorScheme`/`darkColorScheme`
> args) and re-run `tmp/contrast.py` if any token moves.

- **`Theme.kt`:** today it unconditionally builds `dynamicLight/DarkColorScheme(context)`. A chosen
  palette becomes a static `ColorScheme(...)` (the §3 hexes, error/inverse roles filled from the
  generator) selected by a new persisted setting; dynamic scheme remains one branch of that choice.
  `MotionScheme.expressive()` and the system-bar `SideEffect` are untouched.
- **No hex in UI code** still holds: palettes live in one `ui/theme/BrandPalettes.kt` (or similar)
  exposing `ColorScheme` builders; screens keep semantic roles per `docs/ui-design.md` §5.
- **Setting surface:** a Settings row (the connected `ToggleButton`/radio pattern already in
  `SettingsScreen.kt`) for Brand color → P1–P4 or Wallpaper; Theme-mode row unchanged. This is the
  `IDEAS.md` accent-picker item, re-scoped from "any color" to "curated palette + wallpaper".
- **Keyboard:** `:keyboard-ui` reads the same `MaterialTheme`, so the chosen palette flows to the
  real IME for free — verify chip/banner contrast there per spec §9 (panel is `surfaceContainer`).
- **Tests:** none pin colors today (spec §8 established this); a palette swap needs only the visual
  acceptance checklist, plus the §4 re-run if any token moves.
- The OKLCH generator (`tmp/make-palettes.py`) is throwaway; if palettes become permanent, port the
  chosen hexes as literals with a comment pointing at the logo extraction, or vendor a working
  material-color-utilities.

## 7. Reproducing

```sh
python3 tmp/extract-logo.py app/src/main/res/mipmap-xxxhdpi/ic_launcher.png
python3 tmp/make-palettes.py        # writes tmp/palettes.json, prints contrast verdicts
python3 tmp/build-mockup.py         # writes tmp/palette-proposals.html
```

All scratch artifacts live in gitignored `tmp/`; this doc is the only committed piece.