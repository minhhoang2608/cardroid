#!/usr/bin/env bash
# Sourced by build.sh for release builds: functions only, no key access (#97).

# manifest_version <AndroidManifest.xml>  prints "<versionName> <versionCode>"
manifest_version() {
  local name code
  name="$(grep -o 'android:versionName="[^"]*"' "$1" | head -1 | cut -d'"' -f2)"
  code="$(grep -o 'android:versionCode="[^"]*"' "$1" | head -1 | cut -d'"' -f2)"
  echo "$name $code"
}

# release_check <repo dir>  returns 1 with a message when the tree is not fit for a release build
release_check() {
  local repo="$1" name code tag prev prevcode t pn pc
  read -r name code < <(manifest_version "$repo/app/AndroidManifest.xml")
  tag="v$name"
  if [[ -n "$(git -C "$repo" status --porcelain)" ]]; then
    echo "release check failed: the working tree is dirty (commit or stash first)" >&2
    return 1
  fi
  if ! git -C "$repo" tag --points-at HEAD | grep -qx -- "$tag"; then
    echo "release check failed: HEAD does not carry the tag $tag" >&2
    return 1
  fi
  prev=""
  while read -r t; do
    [[ "$t" == "$tag" ]] && continue
    git -C "$repo" show "$t:app/AndroidManifest.xml" >/dev/null 2>&1 || continue
    prev="$t"
    break
  done < <(git -C "$repo" tag --list 'v*' --sort=-version:refname)
  if [[ -n "$prev" ]]; then
    prevcode="$(git -C "$repo" show "$prev:app/AndroidManifest.xml" | grep -o 'android:versionCode="[^"]*"' | head -1 | cut -d'"' -f2)"
    if [[ ! "$prevcode" =~ ^[0-9]+$ ]] || ! ((code > prevcode)); then
      echo "release check failed: versionCode $code is not greater than $prevcode of $prev" >&2
      return 1
    fi
  fi
  return 0
}
