#!/usr/bin/env bash
# Materialize / package the Mawrid Quran Android project.
# Usage:
#   ./materialize_project.sh          # creates MawridQuran.zip in parent dir
#   ./materialize_project.sh /out/dir # copies tree to /out/dir/MawridQuran
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
NAME="MawridQuran"

if [[ "${1:-}" == "" ]]; then
  OUT_ZIP="$(dirname "$ROOT")/${NAME}.zip"
  echo "Packaging $ROOT -> $OUT_ZIP"
  (
    cd "$(dirname "$ROOT")"
    zip -r "$OUT_ZIP" "$NAME" \
      -x "$NAME/.gradle/*" \
      -x "$NAME/**/build/*" \
      -x "$NAME/local.properties" \
      -x "$NAME/.idea/*"
  )
  echo "Done: $OUT_ZIP"
  echo ""
  echo "Bundled Hafs text, Tajweed annotations, database, and font are included."
  echo "Run: cd $NAME && python3 tools/verify_quran_text.py"
else
  DEST="$1/$NAME"
  echo "Copying project to $DEST"
  mkdir -p "$1"
  rsync -a --exclude '.gradle' --exclude 'build' --exclude 'local.properties' --exclude '.idea' \
    "$ROOT/" "$DEST/"
  echo "Done: $DEST"
fi
