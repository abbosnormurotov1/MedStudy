#!/usr/bin/env bash
# Extracts the text of PDFs with PDFBox (already in the Gradle cache as a test dependency).
# Writes <out-dir>/<name>.txt and prints the page count of each file.
# Usage: bash extract_pdf_text.sh <out-dir> <file.pdf>...
set -eu
OUT="${1:?output directory}"; shift
mkdir -p "$OUT"
HERE="$(cd "$(dirname "$0")" && pwd)"
G=/c/Users/abbos/.gradle/caches/modules-2/files-2.1
# Only the binary jar: the cache also holds -sources and -javadoc jars with the same prefix.
find_jar() { find "$G/$1" -name "$2" ! -name "*-sources.jar" ! -name "*-javadoc.jar" | head -1; }
P="$(find_jar org.apache.pdfbox/pdfbox 'pdfbox-2.*.jar')"
F="$(find_jar org.apache.pdfbox/fontbox 'fontbox-2.*.jar')"
C="$(find_jar commons-logging 'commons-logging-*.jar')"
[ -n "$P" ] && [ -n "$F" ] && [ -n "$C" ] || { echo "PDFBox not in the Gradle cache — run the unit tests once first"; exit 1; }
JAVA="${JAVA_HOME:-/c/Users/abbos/.jdks/temurin-21.0.13}/bin/java"
ARGS=()
for f in "$@"; do ARGS+=("$(cygpath -w "$f")"); done
"$JAVA" -Dout="$(cygpath -w "$OUT")" -cp "$(cygpath -w "$P");$(cygpath -w "$F");$(cygpath -w "$C")" "$(cygpath -w "$HERE/ExtractPdfText.java")" "${ARGS[@]}" 2>&1 | grep -v WARN
