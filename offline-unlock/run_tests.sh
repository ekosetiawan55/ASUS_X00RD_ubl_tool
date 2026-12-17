#!/bin/sh
# One-command verification: Python tests + JVM test + APK build.
set -eu
HERE=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
TMP="${TMPDIR:-/tmp}/offline-unlock-tests"
mkdir -p "$TMP"

echo "== Python unit tests =="
python3 -m unittest discover -s "$HERE" -v

echo "== Python fuzz (forged ISNs + mutations) =="
python3 "$HERE/fuzz_test.py"

echo "== JVM host test (Java crypto core) =="
javac -d "$TMP" \
    "$HERE/android/src/com/example/offlineunlock/SignatureForge.java" \
    "$HERE/android/src/com/example/offlineunlock/VariantConfig.java" \
    "$HERE/android/tests/TestSignatureForge.java"
java -cp "$TMP" TestSignatureForge

echo "== Android APK build =="
sh "$HERE/android/build-apk.sh"

echo "ALL CHECKS PASSED"
