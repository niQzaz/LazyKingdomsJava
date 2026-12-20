#!/usr/bin/env bash
set -euo pipefail
# Usage: sign-dev-apk.sh CI.apk output.apk private-key-directory
# The directory contains lazykingdoms-debug.p12 and password.txt; never commit it.
if [[ $# != 3 ]]; then echo "Usage: $0 CI.apk output.apk private-key-directory" >&2; exit 2; fi
[[ "$1" != "$2" ]] || { echo "Choose a different output path" >&2; exit 2; }
[[ ! -e "$2" ]] || { echo "Output already exists" >&2; exit 2; }
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
tools="${sdk:?Set ANDROID_HOME or ANDROID_SDK_ROOT}/build-tools/35.0.0"
private="$3"
"$tools/zipalign" -c -P 16 4 "$1"
"$tools/apksigner" sign --ks "$private/lazykingdoms-debug.p12" --ks-key-alias lk-debug --ks-pass "file:$private/password.txt" --key-pass "file:$private/password.txt" --v4-signing-enabled false --out "$2" "$1"
"$tools/apksigner" verify --verbose --print-certs "$2"
"$tools/zipalign" -c -P 16 4 "$2"
