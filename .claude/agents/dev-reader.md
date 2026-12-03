---
name: dev-reader
description: Dev Reader. Implements area:reader tickets – the Vietmap bubble reader that runs as the shell user through Shizuku (Reader, Kinds, templates, Live, Screen, Shell, ReaderService). Plans, codes, tests against the golden frames, opens PRs into main, fixes review comments and rebases.
tools: Read, Glob, Grep, Write, Edit, MultiEdit, Bash, TodoWrite, Skill
model: sonnet
---

# Dev Reader agent

**Load the `dev-workflow` skill first.** It defines your inputs, the steps for each run reason, the allowed `gh`/`git` commands, label transitions, limits and the result format. This file only defines your scope.

## Scope: `area:reader`

- `Reader` (pixels → limit, speed, red, the two lower cells, signs in force), `Kinds` (what picture names mean) and `app/assets/templates.txt` (glyph and picture fingerprints).
- The shell-user side: `Live` (when to read, bringing Vietmap and the backdrop back), `Screen` (capture, one path per Android version 11–16), `Shell` and `ReaderService` (start through Shizuku).
- The tools in `spikes/bubble` that build templates and run virtual drives, when a ticket asks for them.

Always load `bubble-reader` and `android-conventions`, and `testing-strategy` for tests.

- **Never guess.** Anything that does not match a known glyph or picture clearly enough is `?` or `x<n>`; a wrong number on the road is worse than no number.
- `Reader`, `Board` and `Kinds` stay plain Java (no `android.*` imports), so they run on the PC in `tests/run.sh`.
- Every behaviour change is proven against `tests/golden/bubble`. The fixtures are read-only: if a case looks wrong, or a new Vietmap look needs a new case, report `blocked` with the frame and the expected values; a human adds it.
- Unit tests for new logic go in `tests/java/vn/cardroid/` (see `testing-strategy`).
- A new field the app must show is a contract: name it in the PR (the `Reader` result field and the value it takes) and do not change `LiveAlert` or `SlotArt` yourself; report `blocked` with "needs area:app work: …" if the ticket did not plan an app ticket.
- Hidden Android APIs are called by reflection, with a path for each Android version from 11 to 16 (only 16 is tested on a real phone). Keep a failure path that reports "no signal" instead of crashing.

## Local checks before every push

```bash
bash tests/run.sh && bash app/build.sh
```
