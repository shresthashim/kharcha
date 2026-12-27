#!/usr/bin/env bash
# Sign an already assembled release. Keys and passwords stay outside the Gradle process.
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."

: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
: "${KHARCHA_KEYSTORE:?Set KHARCHA_KEYSTORE to a private keystore outside the repository}"
tools="$ANDROID_HOME/build-tools/36.0.0"
unsigned=app/build/outputs/apk/release/app-release-unsigned.apk
out=build/deliverables
mkdir -p "$out"
work=$(mktemp -d "$out/.signing-XXXXXX")
trap 'rm -rf -- "$work"' EXIT

python3 scripts/audit_manifest.py --release "$unsigned"
"$tools/zipalign" -c -P 16 4 "$unsigned"
version=$("$ANDROID_HOME/cmdline-tools/latest/bin/apkanalyzer" manifest version-name "$unsigned")
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "Expected a release version" >&2; exit 1; }
name="Kharcha-$version.apk"
options=(--ks "$KHARCHA_KEYSTORE" --ks-key-alias "${KHARCHA_KEY_ALIAS:-kharcha}")
if [[ -n "${KHARCHA_PASSWORD_FILE:-}" ]]; then
    options+=(--ks-pass "file:$KHARCHA_PASSWORD_FILE")
fi
"$tools/apksigner" sign "${options[@]}" --v4-signing-enabled false --out "$work/$name" "$unsigned"
"$tools/apksigner" verify --verbose --print-certs "$work/$name"
"$tools/zipalign" -c -P 16 4 "$work/$name"
python3 scripts/audit_manifest.py --release "$work/$name"
python3 - "$work/$name" <<'PY'
import hashlib
from pathlib import Path
import sys
from zipfile import ZipFile

apk = Path(sys.argv[1])
with ZipFile(apk) as archive:
    architectures = {name.split("/")[1] for name in archive.namelist()
                     if name.startswith("lib/") and name.endswith("/libsqlcipher.so")}
    if archive.testzip() or architectures != {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"}:
        sys.exit("Expected a complete universal APK")
checksum = hashlib.sha256(apk.read_bytes()).hexdigest()
apk.with_suffix(".apk.sha256").write_text(f"{checksum}  {apk.name}\n", encoding="ascii")
PY
mv -- "$work/$name" "$work/$name.sha256" "$out/"
echo "Verified $out/$name"
