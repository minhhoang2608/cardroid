---
name: bubble-reader
description: How Cardroid reads the Vietmap Live bubble – capture region, the 2x2 bubble layout, glyph templates and icon fingerprints in app/assets/templates.txt, the never-guess thresholds, signs in force, stale handling, and how a change is proven with golden frames. Load for any area:reader ticket or when a ticket uses a new reading.
---

# Bubble reader

## What is read

Vietmap Live (3.4.x) shows a translucent 2×2 bubble in the upper-left half of the screen. Cardroid keeps a dim, nearly black backdrop (`BlackActivity`) under it, so the bubble's pixels stand on a known colour.

| Cell         | Content                                             | `Reader.Result`                         |
| ------------ | --------------------------------------------------- | --------------------------------------- |
| top left     | speed limit (number)                                | `limit`                                 |
| top right    | current speed; the whole bubble turns red when over | `speed`, `red`                          |
| bottom left  | next sign or camera + distance                      | `sign`, `signDistance`, `signPic`       |
| bottom right | the following one + distance                        | `camera`, `cameraDistance`, `cameraPic` |
| right of it  | signs in force, stacked top to bottom               | `extras`, `extraKinds`                  |

`found=false` when no bubble is seen. Speed is never shown in the slot; it only decides red.

## Templates (`app/assets/templates.txt`)

- Glyph lines: `<char> <aspect> <hex>`: digits `0`–`9`, `m`, `k`, as 12×18 (`GW`×`GH`) grey levels; there are two sets (normal and bold).
- Icon lines: `#<name> <hex>`: 16×16 (`IW`) fingerprints of the pictures in the lower cells and the in-force column (`camera`, `ai`, `redlight`, `speedcam`, `nopass`, `noparkstop`, `turn_*`, …).
- A match is accepted only if its mean absolute difference is below `MAX_DIFF` **and** beats the runner-up by `MIN_MARGIN`. Otherwise the glyph is `?` and the picture is `x<n>` (unknown, the slot draws the captured picture as is).
- Names mean things through `Kinds` (`Kinds.camera`, `Kinds.drawn`, `Kinds.stays`, `Kinds.name` for the Vietnamese label). A new name the slot should draw itself needs both a `Kinds` entry (reader) and a drawing in `SlotArt` (app).

## Rules

- **Never guess.** Do not lower thresholds, widen margins or add fallbacks that turn an unclear reading into a number. A wrong limit on the road is worse than `?`.
- Fingerprints are made from real captures with the tools in `spikes/bubble` (or from Vietmap's own icon, scaled the same way). Never hand-edit hex.
- Stale or lost readings: `LiveAlert` keeps one unreadable frame's previous value briefly, then shows unknown; no bubble for a while ends in "Mất tín hiệu". Keep that path working when you add fields.
- `Reader`, `Board` and `Kinds` stay pure Java (no `android.*`), so `tests/run.sh` runs them on the PC.
- Capture (`Screen`) and everything in `Live` run as the shell user through Shizuku, use hidden APIs by reflection, with one path per Android version from 11 to 16 (only 16 is tested on a real phone). A failure is "no signal", never a crash loop.
- Only the bubble region and the in-force column (or the upper-left area while the backdrop is open) are captured. Frames stay in memory.

## Proving a change

1. A human adds golden frames for the new look (`tests/golden/bubble/*.png` + JSON). If the ticket needs a case that is not there, report `blocked` and say which frame and values.
2. Change `Reader` / templates until `bash tests/run.sh golden` passes **all** cases, old and new.
3. Add unit tests for any new pure logic (`tests/java/vn/cardroid/`).
4. List the real-device checks: the live bubble on the phone, and what the slot then shows on Android Auto.
