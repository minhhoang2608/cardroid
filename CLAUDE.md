# Cardroid – rules for every agent

Cardroid shows Vietmap Live's speed-limit and camera alerts on Android Auto, next to the **car version of Google Maps**. It reads the Vietmap bubble on the phone through Shizuku (no root, no changes to Vietmap or Android Auto) and draws its own 2×3 slot over Android Auto's weather card. Android 11 and later; tested only on Android 16 (Galaxy M15 is the test phone, a VinFast VF7 the test car). Version 1 is built and released on GitHub Releases; the factory works on what comes next.

The project is built by an AI software factory. Read the source documents before you plan anything:

| Document                      | Content                                                                    |
| ----------------------------- | -------------------------------------------------------------------------- |
| `docs/plan.md`                | Product: what exists (1.0.1), the backlog, what was ruled out (Vietnamese) |
| `docs/tech-stack.md`          | Technical decisions (Vietnamese)                                           |
| `docs/ai-software-factory.md` | How the factory works (Vietnamese)                                         |
| `docs/factory-setup.md`       | Human setup checklist                                                      |
| `docs/design/README.md`       | Screens and the car slot, exported from the design canvas                  |

`docs/` is **human-owned input**. Agents read it and never edit it.

**Design reference:** <https://claude.ai/artifact/As5j5zDPoy1pzHSU5BUntA> ("Màn hình Cardroid"). It needs a claude.ai login, so agents in CI can't open it. **Use the exports in `docs/design/` instead.** Never invent branding. If a UI ticket depends on a visual detail that isn't there, report `blocked`.

## Repository layout

```text
app/             The Android app: AndroidManifest.xml, res/, assets/ (templates.txt, fonts, licences), src/vn/cardroid/*.java
app/build.sh     Builds the APK with plain SDK tools (no Gradle); app/libs.sh fetches pinned libraries
tests/run.sh     Plain-Java unit tests and golden bubble tests on the PC (no device)
tests/java/      Unit tests and the golden runner
tests/golden/    Golden bubble frames – READ-ONLY for agents
docs/            Human-owned requirements and design – READ-ONLY for agents
spikes/          Earlier experiments and the bubble tools (template capture, virtual drives)
video/           Setup video and its sources (human-owned)
release/         Signed APKs published by a human (not in git)
.claude/         Agent definitions, skills, hooks, settings
.github/         Workflows, factory limits (factory.env), templates, ruleset
scripts/         setup-labels.sh, factory/*.sh (workflow helpers)
```

CI calls exactly these commands; keep them working on Linux and Git Bash:

- `bash tests/run.sh unit`, `bash tests/run.sh golden` (or no argument for both)
- `bash app/build.sh` (debug key unless `release` is passed; a human makes release builds)
- `npm ci && npm run format:check` (Prettier for Markdown, YAML, JSON and the hooks)

## Branches

- `main` is the only long-lived branch. Every PR targets `main`; the Tester tests `main`. There is no dev branch and no nightly build: what is on `main` is the product, and a human tags releases (`v1.0.1`, …) with the signed APK.
- Work branches: `feat/<issue>-<slug>` and `fix/<issue>-<slug>`, for example `feat/12-nopass-sign`. The issue number in the branch name is how workflows link a PR to its ticket.
- Never push to `main` directly. Rewrite history only on your own work branch, and only with `git push --force-with-lease`.
- PR bodies use `Refs #<issue>`, **never** `Closes`/`Fixes`, because the Tester closes tickets after verifying them on `main`.

## Label state machine

Each issue carries **exactly one** `status:*` label. Workflow scripts (`scripts/factory/`) move tickets between statuses. **Agents do not add or remove `status:*`, `agent:*` or `needs-human` labels themselves.** They report what happened in `.factory/result.json` (see the `factory-protocol` skill).

```text
BA feature (user-facing, no area) ── status:triage
        │ Tech Lead triage splits it by Dev area
        ├─► parent feature: type:epic, no status, never assigned
        └─► sub-tickets (area:app / area:reader / area:infra / both) ── status:ready
                 │ (agent:dev-* assigned)
                 ▼
           status:in-progress → status:review ⇄ status:changes-requested / status:needs-rebase
                 │ merge into main
                 ▼
           status:testing → status:done (closed by Tester)   ── fail → new type:bug (status:triage)
All sub-tickets closed → BA verifies the parent feature end to end → closed (status:done)
```

| Label                                                        | Meaning                                                                                                                     |
| ------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------- |
| `status:triage`                                              | New ticket, waiting for Tech Lead                                                                                           |
| `status:ready`                                               | Triaged, waiting for assignment                                                                                             |
| `status:in-progress`                                         | A Dev is working on it                                                                                                      |
| `status:review`                                              | PR open, waiting for Tech Lead review                                                                                       |
| `status:changes-requested`                                   | Tech Lead (or CI) asked for changes                                                                                         |
| `status:needs-rebase`                                        | PR conflicts with `main`                                                                                                    |
| `status:testing`                                             | Merged into `main`, waiting for Tester                                                                                      |
| `status:done`                                                | Verified on `main`, closed                                                                                                  |
| `agent:dev-app` / `agent:dev-reader` / `agent:dev-fullstack` | Which Dev owns the ticket                                                                                                   |
| `needs-human`                                                | Stuck: every agent skips it until a human removes the label                                                                 |
| `test:real-device`                                           | Needs a check on the real phone or in the car (paired with `needs-human`)                                                   |
| `type:feature` / `type:bug` / `type:chore`                   | Ticket type                                                                                                                 |
| `type:epic`                                                  | Parent feature split into sub-tickets by the Tech Lead. Never assigned; verified end to end when all sub-tickets are closed |
| `priority:p0`…`priority:p3`                                  | p0 is highest                                                                                                               |
| `area:app` / `area:reader` / `area:infra`                    | Code area, set by the **Tech Lead** (BA features have none). App, Reader, Fullstack (both, infra, overflow)                 |

## Engineering rules

- **The reader never guesses.** A glyph or picture that does not match clearly is `?` or `x<n>`; a lost or stale bubble ends in "Mất tín hiệu". A wrong number on the road is worse than none. See the `bubble-reader` skill.
- **Android 11+ (minSdk 30, target 36), no Gradle.** Java, built by `app/build.sh`; hidden APIs by reflection with a path for each Android version and a safe failure path. App process and shell-user reader stay apart and talk only through `DataProvider`. See `android-conventions`.
- **No new permission, exported component, library or network call** unless the ticket asks for it. Libraries are pinned with SHA-256 in `app/libs.sh`.
- **Privacy:** only the bubble region (and the in-force column) is captured; frames stay in memory, never saved or sent.
- **No secrets.** Never read, print or commit keys, keystores, `*.pass` files or `.env`. Release signing is human-only.
- **Every change ships with tests:** unit tests for pure logic, golden frames for anything the reader reads, and a list of real-device checks for what only the phone or car can show. See `testing-strategy`.
- **`tests/golden/` is read-only for agents.** If a golden case looks wrong or a new one is needed, stop and report `blocked`. Never change a fixture or loosen a threshold to make code pass.
- Keep each PR to one ticket. No drive-by refactors. Follow the style of the file you edit.
- **Formatting is Prettier** for Markdown, YAML, JSON and the hooks (`.prettierrc.json` / `.prettierignore`; `npm ci` at the repo root). Java has no formatter: match the file.
- Write tickets, PRs, commits, code and comments in English. User-facing UI strings are Vietnamese.
- Use Conventional Commit messages that mention the issue, for example `feat(reader): read the no-overtaking sign (#12)`.
- **No AI attribution, anywhere.** Commit messages must not contain a `Co-Authored-By:` trailer, and PR descriptions and comments must not contain "Generated with Claude Code" (or similar). A hook blocks both, and CI fails the PR if a commit has one.

## Definition of Done (a ticket can only reach `status:done` if)

1. Every acceptance criterion in the issue is implemented and checked off in the PR.
2. The APK builds and all unit and golden tests pass in CI (`ci-gate` is green).
3. New or changed behaviour has tests; reader changes are proven by golden frames.
4. Tech Lead set `tech-lead-review` to green and merged into `main`.
5. Tester verified the acceptance criteria on `main`. Anything only the phone or the car can show is flagged `test:real-device` for a human.
6. There are no secrets, no TODOs without a linked issue, and no edits to `docs/` or `tests/golden/`.

## Escalation (`needs-human`)

Escalate by reporting `"outcome": "blocked"` with a clear reason in `.factory/result.json`; the workflow adds `needs-human`. Do this when:

- The spec is ambiguous or contradicts `docs/`, a golden case seems wrong, or the ticket needs a golden frame that is not there.
- The change needs secrets, signing, a new library or permission the ticket does not ask for, or edits to `.github/` (agents have no permission for those).
- Something can only be verified on the real phone or in the car.

Workflows also escalate automatically when a limit in `.github/factory.env` is exceeded (review rounds, CI-fix attempts, rebase attempts, repeated agent failures). A Claude **usage-limit** error is not a failure: the run counts as paused and resumes after the limit resets.
