#!/usr/bin/env bash
# Tester helpers (tester.yml).
#   tester.sh collect [tickets|parents]
#       tickets (default): write .factory/input.json with sub-tickets to verify (the Tester's work).
#       parents: write .factory/input-ba.json with parent features whose sub-tickets are all closed.
#       With BA_VERIFIES_FEATURES=true (factory.env) the BA verifies parent features end to end;
#       otherwise the Tester gets them too and the parents list is empty. Output: count
#   tester.sh apply   - close passed tickets, file bugs, flag real-device checks
# Env for apply: OUTCOME, TESTS_RESULT (job result), INPUT_FILE (default .factory/input.json),
#   VERIFIER (Tester or BA, used in comments), plus the result file.
# shellcheck source=scripts/factory/lib.sh
source "$(dirname "$0")/lib.sh"

cmd="${1:?command required}"
INPUT="${INPUT_FILE:-.factory/input.json}"
VERIFIER="${VERIFIER:-Tester}"

collect() {
  local mode="${1:-tickets}" ba_verifies="${BA_VERIFIES_FEATURES:-true}"
  mkdir -p .factory
  [[ "$mode" == parents ]] && INPUT=.factory/input-ba.json
  local list='[]' n row is_parent mc rc
  for n in $(testing_candidates); do
    row="$(gh issue view "$n" --json number,title,body,labels --jq '{number, title, body, labels: [.labels[].name]}')"
    is_parent=false
    jq -e '.labels | index("type:epic")' <<<"$row" >/dev/null && is_parent=true
    # Route: parents go to the BA when enabled; everything else to the Tester.
    if [[ "$mode" == parents ]]; then
      [[ "$is_parent" == true && "$ba_verifies" == true ]] || continue
    else
      [[ "$is_parent" == true && "$ba_verifies" == true ]] && continue
    fi
    # A ticket merged after the commit the tests ran on has no evidence in this run: its own run
    # (dispatched by its merge) verifies it. Without this the Tester judged it against older test results.
    if [[ "$is_parent" == false && -n "${GITHUB_SHA:-}" ]]; then
      mc="$(merge_commit_of_issue "$n")"
      rc=0
      if [[ -n "$mc" ]]; then git merge-base --is-ancestor "$mc" "$GITHUB_SHA" 2>/dev/null || rc=$?; fi
      if ((rc == 1)); then
        log "#$n was merged after the tested commit (${GITHUB_SHA:0:7}); left for its own run"
        continue
      fi
    fi
    if [[ "$is_parent" == true ]]; then
      row="$(jq -c --arg kids "$(children_of "$n" | tr '\n' ' ')" \
        '. + {kind: "parent_feature", sub_tickets: ($kids | split(" ") | map(select(. != "") | tonumber))}' <<<"$row")"
    else
      row="$(jq -c '. + {kind: "ticket"}' <<<"$row")"
    fi
    list="$(jq -c --argjson r "$row" '. + [$r]' <<<"$list")"
  done
  jq -n --argjson issues "$list" \
    --arg tests "${TESTS_RESULT:-unknown}" \
    --arg sha "${GITHUB_SHA:-}" \
    '{main_sha: $sha, tests_job: $tests, issues: $issues}' >"$INPUT"
  local count
  count="$(jq '.issues | length' "$INPUT")"
  set_output count "$count"
  summary "To verify on main ($mode): $count (tests: ${TESTS_RESULT:-?})"
}

open_bug() { # title body area priority -> prints new issue number
  local title="$1" body="$2" area="$3" priority="$4" existing url
  existing="$(gh issue list --state open --label type:bug --search "\"$title\" in:title" --json number,title \
    --jq ".[] | select(.title == \"$title\") | .number" | head -n1)"
  if [[ -n "$existing" ]]; then echo "$existing"; return 0; fi
  [[ "$area" =~ ^area:(app|reader|infra)$ ]] || area=area:app
  [[ "$priority" =~ ^priority:p[0-3]$ ]] || priority=priority:p1
  url="$(gh issue create --title "$title" --body "$body" --label "type:bug,status:triage,$area,$priority")"
  echo "${url##*/}"
}

CHECKLIST_TITLE="Real-device checklist"

# The single human-owned issue that collects checks only a physical phone can do. It carries needs-human
# (agents skip it) and no status label (it is never assigned). Prints its number, creating it when missing.
checklist_issue() {
  local n url
  n="$(gh issue list --state open --label test:real-device --search "\"$CHECKLIST_TITLE\" in:title" --json number,title     --jq ".[] | select(.title == \"$CHECKLIST_TITLE\") | .number" | head -n1)"
  if [[ -z "$n" ]]; then
    url="$(gh issue create --title "$CHECKLIST_TITLE" --label "test:real-device,needs-human" --body       "Checks that only a real phone and car can do (reading the live Vietmap bubble, the slot on Android Auto in the car or the desktop head unit, Shizuku, screen off and touch lock, calls, reconnects). Each verified ticket adds its items here and is closed, so these never block other work. Install the APK from the latest CI run on \`main\`, tick the boxes, and open a \`type:bug\` issue for anything that fails.")"
    n="${url##*/}"
  fi
  echo "$n"
}

# checklist_add <ticket> <title> <notes>: append a section for the ticket (once). Prints the checklist number.
checklist_add() {
  local cl body
  cl="$(checklist_issue)"
  body="$(gh issue view "$cl" --json body --jq .body)"
  if ! grep -qF "### #$1 " <<<"$body"; then
    body="$body

### #$1 $2
_Verified on main \`${GITHUB_SHA:0:7}\`. [run]($RUN_URL)_

$3

- [ ] Checked on a real phone"
    gh issue edit "$cl" --body "$body" >/dev/null
  fi
  echo "$cl"
}

apply() {
  : "${OUTCOME:?}"
  local allowed n
  allowed="$(jq -r '.issues[].number' "$INPUT" | tr '\n' ' ')"
  case "$OUTCOME" in
    paused) return 0 ;;
    failed)
      for n in $allowed; do record_failure "$n" "$VERIFIER verification"; done
      exit 1
      ;;
  esac

  local row verdict notes bug filed=0 title body
  while IFS= read -r row; do
    n="$(jq -r .issue <<<"$row")"
    verdict="$(jq -r .verdict <<<"$row")"
    notes="$(jq -r '.notes // ""' <<<"$row")"
    is_in_list "$n" "$allowed" || { log "ignoring #$n (not a candidate)"; continue; }
    case "$verdict" in
      pass)
        comment "$n" ":white_check_mark: **$VERIFIER: verified on \`main\`** (\`${GITHUB_SHA:0:7}\`).

$notes"
        set_status "$n" status:done
        gh issue close "$n" --reason completed >/dev/null
        ;;
      fail)
        title="$(jq -r '.bug.title // empty' <<<"$row")"
        [[ -z "$title" ]] && title="Acceptance criteria failed for #$n"
        body="$(jq -r '.bug.body // ""' <<<"$row")

---
Found by $VERIFIER while verifying #$n on \`main\` (\`${GITHUB_SHA:0:7}\`). [run]($RUN_URL)"
        bug="$(open_bug "$title" "$body" "$(jq -r '.bug.area // ""' <<<"$row")" "$(jq -r '.bug.priority // ""' <<<"$row")")"
        comment "$n" "<!-- factory:blocking-bug $bug -->
:x: **$VERIFIER:** acceptance criteria not met on \`main\`; see bug #$bug. This ticket is re-verified once #$bug is closed.

$notes"
        filed=$((filed + 1))
        ;;
      real_device)
        # Everything automatable passed: close the ticket and track the phone-only checks in the shared checklist
        # instead of blocking the ticket (and the parent feature) on a human.
        title="$(gh issue view "$n" --json title --jq .title)"
        local cl
        cl="$(checklist_add "$n" "$title" "$notes")"
        comment "$n" ":white_check_mark: **$VERIFIER: verified on \`main\`** (\`${GITHUB_SHA:0:7}\`). Everything that can be tested without a phone passes. The remaining device checks are tracked in #$cl and do not block this ticket.

$notes"
        gh issue edit "$n" --add-label test:real-device >/dev/null
        set_status "$n" status:done
        gh issue close "$n" --reason completed >/dev/null
        ;;
      pending)
        # Evidence is missing for a reason that is not a product defect (tests older than the merge).
        # No bug, no counter: the ticket stays in testing and is verified again by a later run.
        log "#$n pending: $notes"
        ;;
      *) log "unknown verdict '$verdict' for #$n" ;;
    esac
  done < <(jq -c '.results[]?' "$RESULT_FILE")

  while IFS= read -r row; do
    [[ -z "$row" ]] && continue
    title="$(jq -r .title <<<"$row")"
    body="$(jq -r '.body // ""' <<<"$row")

---
Regression found by Tester on \`main\` (\`${GITHUB_SHA:0:7}\`). [run]($RUN_URL)"
    bug="$(open_bug "$title" "$body" "$(jq -r '.area // ""' <<<"$row")" "$(jq -r '.priority // ""' <<<"$row")")"
    log "regression bug #$bug"
    filed=$((filed + 1))
  done < <(jq -c '.regressions[]?' "$RESULT_FILE")

  # Bugs were created with GITHUB_TOKEN, which starts no workflow: hand off to triage explicitly.
  if ((filed > 0)); then dispatch tech-lead-triage.yml; fi
}

# CI failed on main itself: open (or reuse) one p0 regression bug. No Claude needed.
regression() {
  local failed=""
  [[ "${TESTS_RESULT:-}" == failure ]] && failed="CI (APK build, unit and golden tests)"
  [[ -z "$failed" ]] && return 0
  local bug
  bug="$(open_bug "Regression: $failed failing on main" "The Tester run on \`main\` (\`${GITHUB_SHA:0:7}\`) failed: $failed.

Reproduce: re-run the failing job and read its log. Locally: \`bash app/build.sh\` and \`bash tests/run.sh\`.

## Acceptance criteria
- [ ] Tester run on \`main\` is green again.

[run]($RUN_URL)" area:infra priority:p0)"
  summary "Regression bug: #$bug"
  dispatch tech-lead-triage.yml
}

case "$cmd" in
  collect) collect "${2:-tickets}" ;;
  apply) apply ;;
  regression) regression ;;
  *) echo "unknown command $cmd" >&2; exit 2 ;;
esac
