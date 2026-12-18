#!/usr/bin/env bash
# Refuse to distribute an APK that could replace the standard installation.
set -euo pipefail

tools=${1:?Usage: verify_parallel_apk.sh BUILD_TOOLS_DIR APK}
apk=${2:?Missing APK path}
"$tools/apksigner" verify --print-certs "$apk"
badging=$("$tools/aapt2" dump badging "$apk")
grep -q "^package: name='com\.soyunomas\.wifianalyzer\.parallel44' versionCode='17' versionName='4\.4-parallel'" <<< "$badging"
grep -q "^application-label:'NetScope 4.4 Paralelo'$" <<< "$badging"
if grep -q '^application-debuggable' <<< "$badging"; then
    echo "The parallel APK must not be debuggable." >&2
    exit 1
fi
