# Cardroid – AI software factory: setup and operations

This is the **human** checklist. The process itself is described in `docs/ai-software-factory.md`, and the agent rules in `CLAUDE.md`. The factory is the one used for MoneyMates with two differences: **`main` is the only branch** (no `dev`), and there is **no nightly APK build** (every CI run uploads the debug APK instead).

## How it fits together

```text
docs/ push ─► BA: feature tickets ─► Tech Lead triage: split each feature into app / reader / infra sub-tickets
                (user-facing, no area)        (feature becomes a parent; sub-tickets → status:ready)
                                                             │
              (every 30 min, + resume sweep) Tech Lead assign ─► Dev App / Reader / Fullstack ─► PR into main ─► CI (ci-gate)
                                                                                                      │
          Tester ◄── merge into main (status:testing) ◄── Tech Lead review (commit status tech-lead-review)
            │  sub-ticket verified → closed;                │ changes / CI red / conflict
            │  all sub-tickets closed → parent              └──────────────► Dev
            │  feature verified end to end (BA) → closed
            ├─ bug (status:triage)
            └─ phone/car-only checks → "Real-device checklist" issue
```

- **Identity and auth:** every agent runs through `anthropics/claude-code-action@v1`, authenticated with your **Claude Pro** subscription (`CLAUDE_CODE_OAUTH_TOKEN`, no API key). Claude acts on GitHub as the Claude GitHub App.
- **Hand-offs:** state changes (labels, commit status, merge, closing) are made by workflow scripts with `GITHUB_TOKEN`. GitHub doesn't start workflows for `GITHUB_TOKEN` events, so each script explicitly dispatches the next workflow. Dev pushes and PRs use the Claude App token, so they start CI by themselves. A resume sweep every 30 minutes catches anything that was missed.
- **Limits:** `.github/factory.env`.

## One-time setup

### 1. Repository settings

- [ ] Settings → General → Pull Requests: enable **Allow squash merging** and **Automatically delete head branches**. Merge commits and rebase merging can be disabled.
- [ ] Settings → Actions → General:
  - Actions permissions: _Allow all actions_, or _Allow select actions_ with `actions/*`, `anthropics/claude-code-action@*`.
  - Workflow permissions: _Read repository contents_. **Leave** "Allow GitHub Actions to create and approve pull requests" **unchecked**.
- [ ] The repository is public, so Actions minutes are free and rulesets work on the Free plan. Check that `tests/golden/` holds nothing you would not publish (it contains crops of Vietmap's bubble from virtual drives, no location or account data).

### 2. Claude GitHub App and token

- [ ] Install the Claude GitHub App on this repository: run `/install-github-app` in Claude Code, or go to <https://github.com/apps/claude>.
- [ ] Run `claude setup-token` on your machine (logged in with the Pro account) and copy the token.
- [ ] Settings → Secrets and variables → Actions → **Secrets** → `CLAUDE_CODE_OAUTH_TOKEN` = that token. **Do not** create `ANTHROPIC_API_KEY`.
- [ ] If every agent run later fails with an auth error, the token expired: repeat this step.

### 3. Repository variable

- [ ] Settings → Secrets and variables → Actions → **Variables** → `FACTORY_ENABLED` = `false` for now.

### 4. Labels

```bash
gh auth login               # once
scripts/setup-labels.sh     # idempotent; re-run any time
```

### 5. Ruleset for `main`

`ci-gate` can only be picked as a required check after it has run once (this setup PR runs it). `tech-lead-review` appears after the first factory PR is reviewed; you can type the name into the search box. Either apply the JSON:

```bash
gh api -X POST repos/minhhoang2608/cardroid/rulesets --input .github/rulesets/main.json
```

or click it together in Settings → Rules → Rulesets (target `main`, Active):

- [ ] Restrict deletions, Block force pushes.
- [ ] Require a pull request before merging, required approvals **0** (all agents share one identity, so the Tech Lead approves through a status check).
- [ ] Required status checks: `ci-gate` and `tech-lead-review` (any source). **Do not** enable "Require branches to be up to date"; `conflict-check.yml` handles conflicts.
- [ ] Bypass list: **Repository admin – Always**, so you can merge your own PRs (they never get `tech-lead-review`) and push `docs/` changes.

### 6. Design references (keep in sync)

The design canvas (<https://claude.ai/artifact/As5j5zDPoy1pzHSU5BUntA>) needs a claude.ai login, so agents in CI can't open it. Its boards are exported to `docs/design/screens/`, with `docs/design/README.md` as the index. **When you change the design on the canvas, re-export**: ask your local Claude Code to "re-export the design canvas into docs/design" (started with `FACTORY_HUMAN_OVERRIDE=1`), then open a PR.

### 7. Golden bubble frames (`tests/golden/`)

32 cases: 24 real frames from virtual drives on the Galaxy M15, 7 synthetic frames drawn from Vietmap's icons, and the empty screen. `tests/golden/README.md` describes the format. **Agents can't change them.** When Vietmap shows something the reader gets wrong, or a ticket needs a new look (for example the minimum-speed sign), save the reader's debug frame, write the JSON by hand and add it with a local Claude Code started with `FACTORY_HUMAN_OVERRIDE=1` (ignored in GitHub Actions).

### 8. Review the backlog

- [ ] Read "Việc tiếp theo" in `docs/plan.md`. The BA creates tickets only from that list; edit it before the first BA run.

## Start, stop, observe

| Action | How |
| --- | --- |
| **Start** | Merge this setup PR, run the labels script, apply the ruleset, set `FACTORY_ENABLED=true`, then Actions → **BA** → _Run workflow_ (or push a change in `docs/`). |
| **Stop (emergency)** | Set `FACTORY_ENABLED=false`. Every agent workflow exits at its first job. Cancel running runs if needed: `gh run list --status in_progress`, then `gh run cancel <id>`. |
| **Pause one ticket** | Add `needs-human`. Remove it to resume; the resume sweep picks it up within 30 minutes. |
| **Fewer parallel Devs** | Lower `MAX_PARALLEL_DEVS` in `.github/factory.env` (roles are enabled in `DEV_ROLES_PRIORITY` order). |
| **Change requirements** | Edit `docs/plan.md` and merge it into `main`. The BA creates new tickets or comments on affected open ones. |
| **Try a build** | Open the latest CI run on `main` → artifact `cardroid-apk`. It is signed with a throwaway debug key, so it cannot update a release install: uninstall the release first (settings are lost). |
| **Release** | By hand: bump `versionCode` / `versionName` in a PR, merge, `bash app/build.sh release` on your machine (keys in `E:/AndroidDev/keys`), create the GitHub Release with the APK and its SHA-256. |
| **Progress** | Issues filtered by `status:*` labels, or the weekly report. |

## Daily: the `needs-human` queue

Filter issues by `label:needs-human`. Each one has an escalation comment that says why:

- **Spec ambiguous / blocked:** answer in the issue (edit the acceptance criteria if needed) and remove `needs-human`.
- **Golden frame needed:** add the case (section 7), then remove `needs-human`.
- **Limit exceeded** (review rounds, CI-fix, rebase, failures): look at the PR, then fix it yourself, close it, or give the agent a fresh budget. Counters are hidden comments (`<!-- factory:counter review-round -->`); delete them to reset, then remove `needs-human`.
- **Real-device checklist:** install the APK from the latest CI run on `main` (or a release), go through the boxes on the phone and in the car (or the desktop head unit), tick them, and open a `type:bug` for anything that fails.
- **Workflow change needed:** agents cannot edit `.github/`. Apply the change described in the PR yourself.

## Claude Pro usage limit

Agents share your Pro quota with claude.ai and local Claude Code. When the quota runs out, the run finishes **green with a "paused" warning**: labels and counters stay as they were and nothing is escalated. After the reset, the 30-minute resume sweep re-dispatches unfinished work. To spend less, lower `MAX_PARALLEL_DEVS` or `MAX_DEV_RUNS_PER_DAY`, or switch `MODEL_*` in `factory.env`.

## Weekly report

Every Monday at 08:00 (Vietnam time), `weekly-report.yml` opens an issue labelled `report:weekly` and closes last week's: done, blocked (`needs-human`), in progress, and a table of runs per workflow.

## Workflows

| Workflow | Trigger | What it does |
| --- | --- | --- |
| `ci.yml` | PR into main, push to main, dispatch, called by Tester | Factory lint (actionlint, shellcheck, Prettier, hooks), no-attribution check, APK build + unit + golden tests, uploads `cardroid-apk`. `ci-gate` is the required check. |
| `ba.yml` | push to `docs/**` on main (not setup, factory or design docs), dispatch | BA (Opus) creates missing feature tickets from the backlog → triage |
| `tech-lead-triage.yml` | `status:triage` added by a human, dispatch | Splits features into per-area sub-tickets → `status:ready` |
| `tech-lead-assign.yml` | every 30 min, dispatch | Resume sweep, then assign idle Devs |
| `dev.yml` (+ `_dev-agent.yml`) | dispatch, or a human adding `agent:*` / `status:changes-requested` / `status:needs-rebase` | Plan (Opus) → implement (Sonnet) → PR; one concurrency group per role |
| `tech-lead-review.yml` | CI completed on `feat/**` / `fix/**`, dispatch | CI red → back to Dev. Green → review → status + squash merge into main |
| `conflict-check.yml` | push to main, dispatch | Conflicting PRs → `status:needs-rebase` → Dev |
| `tester.yml` | dispatched after each factory merge, or by hand | CI on main → verify acceptance criteria → close, file bugs, add real-device checks |
| `ui-audit.yml` | by hand | Compares phone screens and the slot drawing with `docs/design` and files UI bugs |
| `pr-lint.yml` | PR events | Checks PR title, `Refs #n` and branch name |
| `weekly-report.yml` | Monday 01:00 UTC, dispatch | Weekly report issue (no Claude) |

## Claude Code hooks (`.claude/settings.json`)

They apply to every Claude Code session in this repo: the agents in CI and your local sessions.

| Hook | Event | Effect |
| --- | --- | --- |
| `guard-paths.mjs` | PreToolUse on Read / Edit / Write / MultiEdit / NotebookEdit / Grep | Blocks reading or writing `.env*`, `secrets/`, keys, keystores, `*.p12`, `*.pass` (also outside the repo). Blocks writing `docs/**`, `tests/golden/**` and `release/**` (local override `FACTORY_HUMAN_OVERRIDE=1`, ignored in CI). In CI it also blocks writing `.github/**`, `.claude/**` and `CLAUDE.md`. |
| `guard-bash.mjs` | PreToolUse on Bash | Blocks `git push` to `main`, `--force` / `-f` / `+refspec`, `--force-with-lease` outside `feat/*` / `fix/*`, deleting remote branches, pushing other branches in CI; in CI also `gh pr merge` and status-label edits; shell reads of `.env` and secret variables; shell writes into `docs/`, `tests/golden/`, `release/`; AI attribution in commits and PR text. |
| `format-on-edit.mjs` | PostToolUse on Edit / Write / MultiEdit | Runs Prettier on Markdown, YAML, JSON and JS files, and `shellcheck` on shell scripts, when installed. Remaining problems are fed back to Claude. |

Because the hooks also run in your own local sessions, start Claude Code with `FACTORY_HUMAN_OVERRIDE=1` when you want it to edit `docs/`, `tests/golden/` or `release/`.

## Troubleshooting

- **Nothing happens after a label change:** labels added by workflows don't start workflows (by design). Check that the previous run dispatched the next one; otherwise the resume sweep will.
- **Agent run fails at "Run Claude" with an OIDC or app error:** the Claude GitHub App is missing from the repo, or the workflow file on the PR branch differs from `main`. Agent workflows only work from files merged into `main`.
- **CI fails in "SDK packages":** the runner image changed its Android SDK layout; check `.github/actions/android-setup`.
