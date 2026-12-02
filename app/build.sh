#!/usr/bin/env bash
# Builds the app with plain SDK tools (no Gradle). Output and signing keys stay outside the repo.
# usage: build.sh            debuggable, throw-away test key (made on first use)
#        build.sh release    release key $KEYS/cardroid-release.p12, password in $KEYS/cardroid-release.pass
#
# Works in Git Bash on Windows and on Linux (CI). Paths come from the environment, with the
# maintainer's Windows layout as defaults:
#   ANDROID_HOME   Android SDK with platforms;android-36 and build-tools;36.0.0   (E:/AndroidDev/sdk)
#   JAVA_HOME      JDK 17                                                         (E:/AndroidDev/jdk/jdk-17.0.21.1+2)
#   BUILD_DIR      output folder; the APK is $BUILD_DIR/cardroid.apk              (E:/AndroidDev/build/cardroid)
#   KEYS           signing keys                                                   (E:/AndroidDev/keys)
#   LIBS_DIR       Shizuku API and androidx.annotation, fetched by libs.sh        (E:/AndroidDev/libs/shizuku-13.1.5)
set -euo pipefail
cd "$(dirname "$0")"

win=false
[[ "$(uname -s)" == MINGW* || "$(uname -s)" == MSYS* ]] && win=true
if $win; then EXE=.exe SEP=';'; else EXE='' SEP=':'; fi
# Native Windows tools need E:/x paths, not /e/x.
p() { if $win; then cygpath -m "$1"; else echo "$1"; fi; }

SDK="${ANDROID_HOME:-E:/AndroidDev/sdk}"
JDK="${JAVA_HOME:-E:/AndroidDev/jdk/jdk-17.0.21.1+2}"
OUT="$(p "${BUILD_DIR:-E:/AndroidDev/build/cardroid}")"
KEYS="$(p "${KEYS:-E:/AndroidDev/keys}")"
L="$(p "${LIBS_DIR:-E:/AndroidDev/libs/shizuku-13.1.5}")"
BT="$(p "$SDK/build-tools/36.0.0")"
JAR="$(p "$SDK/platforms/android-36/android.jar")"
JAVA="$JDK/bin"

export JAVA_TOOL_OPTIONS="-Xmx300m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -XX:MaxMetaspaceSize=160m -XX:CompressedClassSpaceSize=32m"

bash ./libs.sh "$L"
LIBS=("$L/x/api/classes.jar" "$L/x/provider/classes.jar" "$L/x/aidl/classes.jar" "$L/x/shared/classes.jar")
CP="$JAR"
for l in "${LIBS[@]}" "$L/annotation.jar"; do CP="$CP$SEP$l"; done

DEBUG=--debug-mode DEX=--debug ALIAS=spike KEY="$KEYS/spike.p12" PASS=pass:android
if [[ "${1:-}" == release ]]; then
  DEBUG='' DEX=--release ALIAS=cardroid KEY="$KEYS/cardroid-release.p12" PASS="file:$KEYS/cardroid-release.pass"
fi

rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/gen" "$KEYS"
if [[ "$ALIAS" == spike && ! -f "$KEY" ]]; then
  "$JAVA/keytool" -genkeypair -keystore "$KEY" -storetype PKCS12 -storepass android -alias spike \
    -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Cardroid Spike"
fi

"$BT/aapt2$EXE" compile --dir res -o "$OUT/res.zip"
# shellcheck disable=SC2086 # $DEBUG is one flag or nothing
"$BT/aapt2$EXE" link $DEBUG -I "$JAR" --manifest AndroidManifest.xml --java "$OUT/gen" -A assets \
  -o "$OUT/base.apk" "$OUT/res.zip"
mapfile -t SRC < <(find src "$OUT/gen" -name '*.java')
"$JAVA/javac" -encoding UTF-8 --release 11 -classpath "$CP" -d "$OUT/classes" "${SRC[@]}"
mapfile -t CLS < <(find "$OUT/classes" -name '*.class')
"$JAVA/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 $DEX --min-api 36 --lib "$JAR" \
  --classpath "$L/annotation.jar" --output "$OUT" "${LIBS[@]}" "${CLS[@]}"
(cd "$OUT" && "$JAVA/jar" uf base.apk classes.dex)
"$BT/zipalign$EXE" -f 4 "$OUT/base.apk" "$OUT/aligned.apk"
"$JAVA/java" -jar "$BT/lib/apksigner.jar" sign --ks "$KEY" --ks-pass "$PASS" --ks-key-alias "$ALIAS" \
  --out "$OUT/cardroid.apk" "$OUT/aligned.apk"
ls -l "$OUT/cardroid.apk"
