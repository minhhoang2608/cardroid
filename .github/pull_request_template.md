<!-- Title: Conventional Commit style, e.g. "feat(reader): read the no-overtaking sign (#12)". Base branch: main. -->

Refs #<!-- issue number. Use "Refs", NOT "Closes"/"Fixes": the Tester closes the ticket after verifying it on main. -->

## Summary

<!-- What changed and why, in 2–5 bullets. -->

## Acceptance criteria

<!-- Copy every AC from the ticket; tick it and name the test that proves it. -->

- [ ] AC1 — covered by `path/to/test`

## Tests

- [ ] Unit tests added/updated (`tests/java`)
- [ ] Golden bubble cases still pass (`tests/golden` is read-only; report `blocked` if a case looks wrong)
- [ ] `bash tests/run.sh` and `bash app/build.sh` pass locally

## Checklist

- [ ] The reader never guesses: an unknown picture stays unknown, a stale bubble shows "Mất tín hiệu"
- [ ] UI text is Vietnamese
- [ ] No new library or permission without the ticket asking for it
- [ ] No keys, passwords or `.env`; no edits to `docs/`, `tests/golden/`, `.github/` or `release/`
- [ ] Real-device checks needed (live bubble / car slot / Shizuku / screen off / calls): <!-- list or "none" -->

## Risks / notes for review
