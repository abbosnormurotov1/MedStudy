#!/usr/bin/env bash
# Checks the built APK (signer + version) and copies it next to the repo as MedStudy-<version>.apk.
# Usage: bash .claude/skills/release/scripts/verify_apk.sh 1.6.0
set -eu
VERSION="${1:?version, e.g. 1.6.0}"
REPO="$(cd "$(dirname "$0")/../../../.." && pwd)"
OUT="$(dirname "$REPO")"
APK="$REPO/app/build/outputs/apk/debug/app-debug.apk"
EXPECTED="d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b"
export JAVA_HOME="${JAVA_HOME:-/c/Users/abbos/.jdks/temurin-21.0.13}"
SIGNER="$("$JAVA_HOME/bin/java" -jar /c/Users/abbos/AppData/Local/Android/Sdk/build-tools/35.0.0/lib/apksigner.jar verify --print-certs "$APK" | grep "SHA-256" | awk '{print $NF}')"
NAME="$(grep -o '"versionName": "[^"]*"' "$REPO/app/build/outputs/apk/debug/output-metadata.json" | cut -d'"' -f4)"
echo "signer: $SIGNER"
echo "versionName in APK: $NAME"
[ "$SIGNER" = "$EXPECTED" ] || { echo "ERROR: unexpected signer — the phone would refuse this update"; exit 1; }
[ "$NAME" = "$VERSION" ] || { echo "ERROR: APK is $NAME, expected $VERSION (rebuild?)"; exit 1; }
cp "$APK" "$OUT/MedStudy-$VERSION.apk"
sha256sum "$OUT/MedStudy-$VERSION.apk"
