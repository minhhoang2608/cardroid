#!/usr/bin/env bash
# Fetches the compile-time libraries (Shizuku API 13.1.5, MIT; androidx.annotation 1.3.0, Apache-2.0)
# from Maven Central (Shizuku) and Google Maven (AndroidX) into $1, checks their SHA-256 and unpacks the aars. Idempotent.
# usage: libs.sh <dir>
set -euo pipefail

dir="${1:?usage: libs.sh <dir>}"
mkdir -p "$dir/x"
M=https://repo1.maven.org/maven2
# AndroidX is published on Google's Maven repository, not on Maven Central.
G=https://dl.google.com/dl/android/maven2

# file|url|sha256
libs=(
  "api.aar|$M/dev/rikka/shizuku/api/13.1.5/api-13.1.5.aar|4def9bde498ef8626614c2fc5db9af4749c86f16f6c33e3f5658d35e70bab59b"
  "provider.aar|$M/dev/rikka/shizuku/provider/13.1.5/provider-13.1.5.aar|b0f18cd9812464ec171c53cac93a819fe411718a3965c311f01eb4de265381b3"
  "aidl.aar|$M/dev/rikka/shizuku/aidl/13.1.5/aidl-13.1.5.aar|33fe7191cdd69fcb66d649264f3b0c47acb2f3d6343afc05b98dbbff6f221963"
  "shared.aar|$M/dev/rikka/shizuku/shared/13.1.5/shared-13.1.5.aar|4659642c9339be0a26e9c65bb8648f7ad6d8f4a465f557993ccbc78802381635"
  "annotation.jar|$G/androidx/annotation/annotation/1.3.0/annotation-1.3.0.jar|97dc45afefe3a1e421da42b8b6e9f90491477c45fc6178203e3a5e8a05ee8553"
)

for entry in "${libs[@]}"; do
  IFS='|' read -r file url sum <<<"$entry"
  if [[ ! -f "$dir/$file" ]] || ! echo "$sum  $dir/$file" | sha256sum -c --status; then
    curl -fsSL -o "$dir/$file" "$url"
    echo "$sum  $dir/$file" | sha256sum -c --status || {
      echo "SHA-256 mismatch for $file" >&2
      rm -f "$dir/$file"
      exit 1
    }
  fi
  if [[ "$file" == *.aar ]]; then
    name="${file%.aar}"
    if [[ ! -f "$dir/x/$name/classes.jar" ]]; then
      mkdir -p "$dir/x/$name"
      (cd "$dir/x/$name" && unzip -oq ../../"$file" classes.jar)
    fi
  fi
done
