---
name: pr-review-checklist
description: What the Tech Lead checks when reviewing a factory PR into main – acceptance criteria coverage, tests, the never-guess rule of the reader, Android version and process rules, security, scope – and how to write the verdict. Load in review mode.
---

# PR review checklist

Work through it in order. **Blocking** items mean `changes_requested`. Advisory items go in the body but don't block.

## 1. Ticket fit (blocking)

- [ ] PR body has `Refs #<n>` (not `Closes`), base `main`, branch `feat|fix/<n>-…`.
- [ ] **Every acceptance criterion is implemented.** Map each AC to the code that implements it.
- [ ] **Every acceptance criterion is proven by a test** that asserts the actual behaviour (unit or golden), or is listed as a real-device check when only the phone or car can show it.
- [ ] Nothing out of scope: no unrelated refactors, no features that aren't in the ticket.

## 2. Correctness (blocking)

- [ ] **The reader never guesses.** Unclear glyphs give `?`, unknown pictures `x<n>`, a lost or stale bubble ends in "Mất tín hiệu". No threshold loosened just to make a case pass.
- [ ] Every golden case still passes; reader changes come with the golden cases the ticket named.
- [ ] `Board` / `LiveAlert` keep the cell order rules (new sign at the end, the rest move up, signs in force keep their place without a distance).
- [ ] The slot (`SlotArt`) sizes everything as fractions of the height, and long words shrink to fit; colours follow `docs/design/`.
- [ ] Failure paths: hidden-API calls by reflection catch their errors and report no signal instead of crashing; services recover by themselves as before.
- [ ] Threads: UI and `Lock` on the main thread, capture and reading off it; nothing blocks the binder call from the reader.

## 3. Android and process rules (blocking)

- [ ] Shell-user code (`Live`, `Screen`, `SlotLayer`, `ReaderService`) and app-process code stay apart; they talk only through `DataProvider`.
- [ ] Pure classes (`Board`, `Kinds`, `Reader`) import no `android.*`.
- [ ] No new permission, exported component, library or Gradle file unless the ticket asks for it. A new library is pinned with SHA-256 in `app/libs.sh` and its licence added.
- [ ] UI text is Vietnamese and matches `docs/plan.md`.
- [ ] Debug-only test hooks stay debug-only (release builds ignore them).

## 4. Security and privacy (blocking)

- [ ] No keys, passwords, keystores or `.env` files. Nothing under `release/`.
- [ ] Captures stay in memory: no frame is saved or sent anywhere except the debug capture the ticket asks for.
- [ ] No network calls added.
- [ ] No edits to `docs/`, `tests/golden/`, `.github/` or `.claude/`.
- [ ] No AI attribution: no `Co-Authored-By:` in commits, no "Generated with Claude Code" in the PR description.

## 5. Quality (advisory unless severe)

- Readable names, small methods, decisions in pure helpers that tests can reach.
- Comments explain why (Vietmap or Android Auto quirks), in the style of the file.
- No dead code, debug logs left on, or TODOs without a linked issue.
- Real-device checks listed in the PR when the slot, the backdrop, Shizuku or recovery are touched.

## Writing the verdict

- `approve`: one short paragraph on what was checked, then any advisory notes.
- `changes_requested`: a numbered list. Each item has `path:line`, the problem, and what done looks like. Re-check the previous round's items first, and say which are resolved. Don't add new nitpicks in later rounds unless they're bugs.
- `needs_human`: only for a product or spec question. State the exact question and the options.
