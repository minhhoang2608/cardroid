# Golden fixtures

Canonical cases for the bubble reader. **Read-only for agents** (Claude Code hooks block writes here). If a case looks wrong, a Dev reports `blocked`; it never changes the fixture to make code pass. Humans change cases with a local Claude Code session started with `FACTORY_HUMAN_OVERRIDE=1`.

Runner: `tests/run.sh golden` (CI runs it on every PR; `tests/java/vn/cardroid/ReaderGoldenTest.java`).

## `bubble/`

One case = a frame (PNG, what the reader captures on the phone: 700×1400, the Vietmap bubble over Cardroid's black screen) and a JSON file:

```json
{
  "name": "What the frame shows",
  "frame": "real-06-red-60-78kmh-ai-40.png",
  "expected": {
    "found": true,
    "red": true,
    "limit": "60",
    "speed": "78",
    "sign": "ai",
    "signDistance": "97m",
    "camera": "40",
    "cameraDistance": "167m",
    "extras": []
  }
}
```

| Field                           | Meaning                                                                                                                                  |
| ------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------- |
| `found`                         | The bubble was found. When false, nothing else is compared.                                                                              |
| `red`                           | Bubble background is red (Vietmap's over-the-limit state).                                                                               |
| `limit`, `speed`                | Text in the top cells. `?` means the reader refused to guess.                                                                            |
| `sign`, `camera`                | Kind in the two lower cells, as the reader names it: a number (limit), `camera`, `ai`, `redlight`, `speedcam`, a name from `app/assets/templates.txt`, `x<n>` for an unknown picture, `-` for an empty cell. |
| `signDistance`, `cameraDistance`| Distance text as shown, `--` when empty.                                                                                                 |
| `extras`                        | Signs in force stacked right of the bubble, top to bottom.                                                                               |

Only the keys present in `expected` are compared, so a case can pin just what it is about.

## Where the cases come from

- `real-*`: frames captured by the reader on a Galaxy M15 during virtual drives (mock GPS) with Vietmap Live 3.4.5, one per distinct combination seen. Expected values were produced by the reader of 1.0.1 and **checked by eye** against each frame on 2026-12-02.
- `synthetic-*`: frames drawn from Vietmap's own icons to cover signs in force (no-overtaking, no-parking, unknown picture), red-light and speed cameras, which the virtual drives did not show.
- `empty-no-bubble`: the black screen alone.

Add a case when Vietmap shows something the reader gets wrong: save the frame (the reader's debug capture), write the JSON by hand from what the frame shows, and run `tests/run.sh golden`.

## `bubble-sizes/`

Full-screen frames (1080×2340, the whole phone screen over Cardroid's black screen) of the Vietmap bubble at Vietmap's 100 %, 150 % and 200 % sizes, anchored to the right edge. At 150 % and 200 % the bubble's right edge is cut off by the screen border. Same JSON format as `bubble/`. Captured on the Galaxy M15 with Vietmap Live 3.4.5 on 2026-12-04, expected values checked by eye.

They are kept apart from `bubble/` until the reader can find the bubble anywhere and at every size (#59). The golden runner does not read this folder yet.
