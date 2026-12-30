# Seed image attributions

Debug-only test fixtures for the demo seeder (`DebugSeeder`, debug source set); not packaged in release builds. These are popular internet images collected from the public internet; provenance and source URLs are not recorded. Where recognizable, the subject is credited below; all rights remain with their respective creators, shows, and rights holders. The project's GPLv3 does not cover these images, and this file is not a license or permission grant; they are included only as non-shipping local test fixtures. They may be replaced or removed once library import/export makes a private test package possible.

| File | Display name | Subject |
|---|---|---|
| `chang.gif` | Chang | Chang from Community |
| `doge.jpg` | Doge | Doge meme |
| `firstworld.jpg` | First World Problems | First World Problems meme |
| `fry.jpg` | Not Sure If | Not Sure If Fry (Futurama) |
| `larry.gif` | Larry David | Larry David |
| `michael.gif` | Michael Scott "No" | Michael Scott from The Office |
| `perry.gif` | Perry | Perry the Platypus |
| `rogers.gif` | Rogers | Fred Rogers (Mister Rogers' Neighborhood) |
| `smart.jpg` | Roll Safe | Roll Safe meme |
| `spongemock.jpg` | Mocking SpongeBob | Mocking SpongeBob meme |

The five GIFs were re-encoded on 2026-12-29 to remove an ordered-dither dot lattice that
was baked into their source frames at GIF-encode time (period-2 dither between palette
colors, visible as a dot grid when tiles are downscaled). Re-encode pipeline: light
smoothing (`boxblur=2:2`) applied to both the palette source and the frames, 256-color
palette, `dither=none` quantization, then `gifsicle -O3 --lossy=80` (perry.gif skips the
gifsicle step to preserve its exact frame count). Dimensions, frame counts, frame
timings, and loop semantics are unchanged; subjects and provenance above are unchanged.