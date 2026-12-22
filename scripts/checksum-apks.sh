#!/usr/bin/env bash
# Write SHA256SUMS.txt for all APKs in the given directory.
set -euo pipefail
APK_DIR="${1:?usage: checksum-apks.sh <apk-dir>}"
cd "$APK_DIR"
mapfile -t files < <(find . -maxdepth 1 -type f -name '*.apk' | sed 's|^\./||' | sort)
if [[ ${#files[@]} -eq 0 ]]; then
  echo "No APKs in $APK_DIR" >&2
  exit 1
fi
sha256sum "${files[@]}" > SHA256SUMS.txt
echo "Wrote SHA256SUMS.txt (${#files[@]} files)"
