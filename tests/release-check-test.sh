#!/usr/bin/env bash
# Tests app/release-check.sh on throw-away git repos (#97). Needs only git, never touches keys.
set -euo pipefail
cd "$(dirname "$0")/.."
# shellcheck source=../app/release-check.sh
source app/release-check.sh

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
fails=0
n=0

manifest() { mkdir -p "$1/app"; printf '<manifest android:versionCode="%s" android:versionName="%s"/>\n' "$3" "$2" > "$1/app/AndroidManifest.xml"; }
newrepo() {
  local d="$tmp/r$n"
  mkdir -p "$d"
  git -C "$d" init -q
  git -C "$d" config user.email t@example.com
  git -C "$d" config user.name t
  git -C "$d" config commit.gpgsign false
  git -C "$d" config tag.gpgsign false
  echo "$d"
}
commit() { git -C "$1" add -A; git -C "$1" commit -qm "$2"; }
# expect <name> <repo> <pass|fail> [message part]
expect() {
  local out rc=0
  out="$(release_check "$2" 2>&1)" || rc=$?
  if [[ "$3" == pass && $rc -eq 0 ]] || [[ "$3" == fail && $rc -ne 0 && "$out" == *"$4"* ]]; then
    echo "ok   $1"
  else
    echo "FAIL $1 (rc=$rc): $out"
    fails=$((fails + 1))
  fi
}

n=1; d="$(newrepo)"; manifest "$d" 1.0.0 10; commit "$d" a; git -C "$d" tag v1.0.0
manifest "$d" 1.0.1 11; commit "$d" b; git -C "$d" tag v1.0.1
expect "tagged, clean, higher code" "$d" pass

n=2; d="$(newrepo)"; manifest "$d" 1.0.0 10; commit "$d" a; git -C "$d" tag v1.0.0
expect "first release, no previous tag" "$d" pass

n=3; d="$(newrepo)"; manifest "$d" 1.0.0 10; commit "$d" a
expect "no tag" "$d" fail "does not carry the tag v1.0.0"

n=4; d="$(newrepo)"; manifest "$d" 1.0.1 11; commit "$d" a; git -C "$d" tag v1.0.0
expect "tag for another version" "$d" fail "does not carry the tag v1.0.1"

n=5; d="$(newrepo)"; manifest "$d" 1.0.0 10; commit "$d" a; git -C "$d" tag v1.0.0; echo x > "$d/new.txt"
expect "dirty tree" "$d" fail "dirty"

n=6; d="$(newrepo)"; manifest "$d" 1.0.0 10; commit "$d" a; git -C "$d" tag v1.0.0
manifest "$d" 1.0.1 10; commit "$d" b; git -C "$d" tag v1.0.1
expect "code equal to previous" "$d" fail "not greater"

n=7; d="$(newrepo)"; manifest "$d" 1.0.0 10; commit "$d" a; git -C "$d" tag v1.0.0
manifest "$d" 1.0.1 9; commit "$d" b; git -C "$d" tag v1.0.1
expect "code lower than previous" "$d" fail "not greater"

n=8; d="$(newrepo)"; echo x > "$d/f"; commit "$d" a; git -C "$d" tag v0.8.0
manifest "$d" 1.0.0 10; commit "$d" b; git -C "$d" tag v1.0.0
expect "old tag without manifest is skipped" "$d" pass

got="$(manifest_version app/AndroidManifest.xml)"
if [[ "$got" =~ ^[0-9]+\.[0-9]+\.[0-9]+\ [0-9]+$ ]]; then echo "ok   manifest_version parses '$got'"; else echo "FAIL manifest_version: '$got'"; fails=$((fails + 1)); fi

[[ $fails -eq 0 ]] || { echo "$fails release-check case(s) failed" >&2; exit 1; }
