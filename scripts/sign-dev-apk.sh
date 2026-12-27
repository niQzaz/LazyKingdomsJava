#!/usr/bin/env bash
set -euo pipefail
# Usage: sign-dev-apk.sh CI.apk output.apk private-key-directory
# The directory contains lazykingdoms-debug.p12 and password.txt; never commit it.
# Optional env: LK_JAVA_HOME or JAVA_HOME (JDK 17+), EXPECTED_VERSION_NAME,
# EXPECTED_VERSION_CODE, EXPECTED_PACKAGE, EXPECTED_CERT_SHA256.
# The password is passed to apksigner via file: and is never echoed.
if [[ $# != 3 ]]; then echo "Usage: $0 CI.apk output.apk private-key-directory" >&2; exit 2; fi
[[ "$1" != "$2" ]] || { echo "Choose a different output path" >&2; exit 2; }
[[ ! -e "$2" ]] || { echo "Output already exists" >&2; exit 2; }
[[ -f "$1" ]] || { echo "Input APK not found: $1" >&2; exit 2; }

expected_cert="${EXPECTED_CERT_SHA256:-4f31560abad81ef35415b9a78ec2ef64d109afdcf4cc0377a220e7b1f1dc1691}"
expected_pkg="${EXPECTED_PACKAGE:-com.niqzaz.lazykingdoms}"
expected_name="${EXPECTED_VERSION_NAME:-}"
expected_code="${EXPECTED_VERSION_CODE:-}"

java_major() {
    local exe="$1" out v
    out="$("$exe" -version 2>&1 | head -n 3 || true)"
    v="$(printf '%s\n' "$out" | sed -n 's/.*version "\([^"]*\)".*/\1/p' | head -n 1)"
    [[ -n "$v" ]] || { echo 0; return; }
    if [[ "$v" == 1.* ]]; then v="${v#1.}"; fi
    v="${v%%[.+-]*}"
    [[ "$v" =~ ^[0-9]+$ ]] && echo "$v" || echo 0
}

resolve_jdk() {
    local explicit="${1:-}" c home exe major
    local -a candidates=()
    [[ -n "$explicit" ]] && candidates+=("$explicit")
    [[ -n "${LK_JAVA_HOME:-}" ]] && candidates+=("$LK_JAVA_HOME")
    [[ -n "${JAVA_HOME:-}" ]] && candidates+=("$JAVA_HOME")
    local path_java=""
    if command -v java >/dev/null 2>&1; then
        path_java="$(command -v java)"
        local real; real="$(readlink -f "$path_java" 2>/dev/null || echo "$path_java")"
        if [[ "$(basename "$(dirname "$real")")" == "bin" ]]; then candidates+=("$(dirname "$(dirname "$real")")"); fi
    fi
    local tried=""
    for c in "${candidates[@]}"; do
        exe="$c/bin/java"
        if [[ ! -x "$exe" ]]; then tried+="$c (no bin/java); "; continue; fi
        major="$(java_major "$exe")"
        if (( major >= 17 )); then echo "$(cd "$c" && pwd)"; return 0; fi
        tried+="$c (Java $major); "
    done
    if [[ -n "$path_java" ]]; then tried+="java on PATH: $path_java (Java $(java_major "$path_java")); "; fi
    echo "apksigner requires JDK 17+. Tried: ${tried:-no java candidates found}. Pass LK_JAVA_HOME or JAVA_HOME pointing to a JDK 17+." >&2
    return 1
}

jdk_home="$(resolve_jdk "${LK_JAVA_HOME:-}")"
export JAVA_HOME="$jdk_home"
export PATH="$JAVA_HOME/bin:$PATH"
echo "JDK for apksigner: $JAVA_HOME (Java $(java_major "$JAVA_HOME/bin/java"))"

sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$sdk" ]]; then echo "Set ANDROID_HOME or ANDROID_SDK_ROOT" >&2; exit 1; fi
tools_name="$(find "$sdk/build-tools" -mindepth 1 -maxdepth 1 -type d -printf '%f\n' 2>/dev/null | grep -E '^[0-9]+(\.[0-9]+)+$' | sort -V | tail -n 1 || true)"
if [[ -z "$tools_name" ]]; then echo "No stable Android build-tools found under $sdk/build-tools" >&2; exit 1; fi
tools="$sdk/build-tools/$tools_name"
private="$3"
[[ -f "$private/lazykingdoms-debug.p12" && -f "$private/password.txt" ]] || { echo "Missing signing files in $private" >&2; exit 2; }

apksigner_version="$("$tools/apksigner" --version 2>&1 | head -n 1 | tr -d '\r')"
[[ -n "$apksigner_version" ]] || { echo "apksigner could not start with Java $(java_major "$JAVA_HOME/bin/java")" >&2; exit 1; }
echo "Build tools: $tools_name; apksigner $apksigner_version"

"$tools/zipalign" -c -P 16 4 "$1"
"$tools/apksigner" sign --ks "$private/lazykingdoms-debug.p12" --ks-key-alias lk-debug \
    --ks-pass "file:$private/password.txt" --v4-signing-enabled false --out "$2" "$1"
verify="$("$tools/apksigner" verify --verbose --print-certs "$2" 2>&1)"
printf '%s\n' "$verify"
if ! printf '%s\n' "$verify" | grep -Eq 'Verifies' || ! printf '%s\n' "$verify" | grep -Eq 'Verified using v2 scheme.*: *true'; then
    echo "APK is not verified with the v2 signature scheme" >&2; exit 1
fi
if ! printf '%s\n' "$verify" | grep -Eq 'Verified using v3 scheme.*: *true'; then
    echo "APK is not verified with the v3 signature scheme" >&2; exit 1
fi
cert="$(printf '%s\n' "$verify" | sed -n 's/.*certificate SHA-256 digest: *\([0-9a-fA-F]\{64\}\).*/\1/p' | head -n 1 | tr 'A-F' 'a-f')"
if [[ -z "$cert" ]]; then echo "Could not read signer certificate digest" >&2; exit 1; fi
if [[ "$cert" != "$(printf '%s' "$expected_cert" | tr 'A-F' 'a-f')" ]]; then
    echo "Certificate mismatch: $cert (expected $expected_cert). Keep the old app and stop." >&2; exit 1
fi
"$tools/zipalign" -c -P 16 4 "$2"
echo "Certificate SHA-256: $cert (matches expected stable dev certificate)"

analyzer="$sdk/cmdline-tools/latest/bin/apkanalyzer"
if [[ -x "$analyzer" ]]; then
    pkg="$("$analyzer" manifest application-id "$2" | tr -d '\r\n' | tr -d ' ')"
    name="$("$analyzer" manifest version-name "$2" | tr -d '\r\n' | tr -d ' ')"
    code="$("$analyzer" manifest version-code "$2" | tr -d '\r\n' | tr -d ' ')"
    echo "Package: $pkg"; echo "Version name: $name"; echo "Version code: $code"
    [[ -z "$expected_pkg" || "$pkg" == "$expected_pkg" ]] || { echo "Package mismatch: $pkg (expected $expected_pkg)" >&2; exit 1; }
    [[ -z "$expected_name" || "$name" == "$expected_name" ]] || { echo "versionName mismatch: $name (expected $expected_name)" >&2; exit 1; }
    [[ -z "$expected_code" || "$code" == "$expected_code" ]] || { echo "versionCode mismatch: $code (expected $expected_code)" >&2; exit 1; }
elif [[ -n "$expected_name" || -n "$expected_code" ]]; then
    echo "apkanalyzer is missing, cannot verify expected version metadata: $analyzer" >&2; exit 1
fi
if command -v sha256sum >/dev/null 2>&1; then sha256sum "$2"; fi
