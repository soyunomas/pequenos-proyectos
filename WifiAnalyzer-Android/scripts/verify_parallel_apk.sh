#!/usr/bin/env bash
# Refuse to distribute an APK that could replace the standard installation.
set -euo pipefail

tools=${1:?Usage: verify_parallel_apk.sh BUILD_TOOLS_DIR APK}
apk=${2:?Missing APK path}
"$tools/apksigner" verify --print-certs "$apk"
badging=$("$tools/aapt2" dump badging "$apk")
grep -q "^package: name='com\.soyunomas\.wifianalyzer\.edition441' versionCode='18' versionName='4\.4\.1'" <<< "$badging"
grep -q "^application-label:'NetScope'$" <<< "$badging"
if grep -q '^application-debuggable' <<< "$badging"; then
    echo "The parallel APK must not be debuggable." >&2
    exit 1
fi
