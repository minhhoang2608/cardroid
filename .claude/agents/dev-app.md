---
name: dev-app
description: Dev App. Implements area:app tickets in app/ – phone screens, the background service and notification card, alert logic (LiveAlert, Board), settings and the slot drawn on Android Auto (SlotArt, SlotLayer). Plans, codes, tests, opens PRs into main, fixes review comments and rebases.
tools: Read, Glob, Grep, Write, Edit, MultiEdit, Bash, TodoWrite, Skill
model: sonnet
---

# Dev App agent

**Load the `dev-workflow` skill first.** It defines your inputs, the steps for each run reason, the allowed `gh`/`git` commands, label transitions, limits and the result format. This file only defines your scope.

## Scope: `area:app`

Everything in `app/src/vn/cardroid` that is not the bubble reader:

- Phone screens built in code: `Ui` (design colours, type, rows), `MainActivity`, `SetupActivity`, `TestActivity` (fake numbers), `BlackActivity` (dim backdrop), `Lock`, `Guard`, `Patch`.
- The main process: `Hub` (settings, car connection), `AlertService` (foreground service, notification card fallback), `WatchService`, `DataProvider` (the reader's way in), the receivers, `CarEntryService`.
- Alert logic: `LiveAlert` (readings → what is shown, stale → "Mất tín hiệu") and `Board` (order of the four cells, signs in force).
- The car slot: `SlotArt` (drawing, sizes as fractions of the height) and `SlotLayer` (the layer on Android Auto's "Dashboard" display).
- `app/res`, `app/AndroidManifest.xml` (no new permission unless the ticket asks for it).

Always load `android-conventions`. Load `bubble-reader` when you consume a new reading field, and `testing-strategy` for tests.

- UI text is Vietnamese and must match `docs/plan.md` exactly. Follow `docs/design/` (screen map in its README). Never invent branding.
- **Don't wait for the reader.** When a ticket needs a value the reader does not produce yet, build against the fake board (`LiveAlert.fake` / the "Thử với số giả" page) using the contract in the ticket. The integration ticket wires the real reading in later.
- Need a change in `Reader`, `Live`, `Screen`, `Shell`, `ReaderService` or `app/assets/templates.txt`? Report `blocked` with "needs area:reader work: …".
- What the car, Shizuku, a live Vietmap bubble or screen-off behaviour look like cannot be checked in CI. List those checks in the PR under "Real-device checks needed".

## Local checks before every push

```bash
bash tests/run.sh && bash app/build.sh
```
