#!/usr/bin/env bash
# Builds the debug APK, runs all unit tests and lint, then prints a short summary.
# Usage (from anywhere): bash .claude/skills/release/scripts/build_check.sh
set -u
REPO="$(cd "$(dirname "$0")/../../../.." && pwd)"
cd "$REPO"
export JAVA_HOME="${JAVA_HOME:-/c/Users/abbos/.jdks/temurin-21.0.13}"
LOG="${TMPDIR:-/tmp}/medstudy-build.log"
./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --continue > "$LOG" 2>&1
echo "gradle exit: $?   (full log: $LOG)"
grep -E "^e: |FAILED|BUILD (SUCCESSFUL|FAILED)" "$LOG" | head -30
grep -ho 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' app/build/test-results/testDebugUnitTest/*.xml \
  | awk -F'"' '{t+=$2;f+=$6;e+=$8} END {print "tests",t,"failures",f,"errors",e}'
echo "lint errors: $(grep -c 'severity="Error"\|severity="Fatal"' app/build/reports/lint-results-debug.xml 2>/dev/null)"
