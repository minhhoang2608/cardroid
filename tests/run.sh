#!/usr/bin/env bash
# Runs the plain-Java tests on the PC: no Android device, no Gradle.
# usage: tests/run.sh [unit|golden|all]     (default all)
# The pure classes under test (Board, Kinds, Reader) are compiled straight from app/src.
# JAVA_HOME defaults to the maintainer's JDK 17 on Windows.
set -euo pipefail
cd "$(dirname "$0")/.."

JDK="${JAVA_HOME:-E:/AndroidDev/jdk/jdk-17.0.21.1+2}"
out="${TEST_BUILD_DIR:-${TMPDIR:-/tmp}/cardroid-tests}"
rm -rf "$out"
mkdir -p "$out"

PURE=(app/src/vn/cardroid/ScreenOff.java app/src/vn/cardroid/Board.java app/src/vn/cardroid/Kinds.java app/src/vn/cardroid/Reader.java app/src/vn/cardroid/Call.java app/src/vn/cardroid/ReaderVersion.java app/src/vn/cardroid/NoShizuku.java app/src/vn/cardroid/DiagLog.java app/src/vn/cardroid/Cells.java app/src/vn/cardroid/Diag.java app/src/vn/cardroid/Recovery.java app/src/vn/cardroid/IdleTimer.java app/src/vn/cardroid/PatchArea.java app/src/vn/cardroid/PowerKey.java app/src/vn/cardroid/Lift.java app/src/vn/cardroid/Layers.java app/src/vn/cardroid/Search.java app/src/vn/cardroid/Tap.java app/src/vn/cardroid/Front.java app/src/vn/cardroid/AppVersion.java app/src/vn/cardroid/OverLimit.java)
mapfile -t TESTS < <(find tests/java -name '*.java')
"$JDK/bin/javac" -encoding UTF-8 --release 11 -d "$out" "${PURE[@]}" "${TESTS[@]}"
"$JDK/bin/java" -Djava.awt.headless=true -cp "$out" vn.cardroid.Check "${1:-all}"
if [[ "${1:-all}" == unit || "${1:-all}" == all ]]; then bash tests/release-check-test.sh; fi
