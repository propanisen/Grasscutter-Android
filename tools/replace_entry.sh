#!/usr/bin/env bash
# Copy an APK and replace one entry. Every other entry is copied as raw bytes: the clone
# APK has a stored resources.arsc whose CRC field is wrong, which Android ignores but
# Python's zipfile refuses. The old signature files are dropped; the APK is signed again.
#
# Usage: replace_entry.sh <in.apk> <out.apk> <entry name> <new file> [store]
# "store" keeps the entry uncompressed, as Android requires for resources.arsc.
set -euo pipefail
IN=$1 OUT=$2 NAME=$3 NEW=$4 MODE=${5:-deflate}

[ "$IN" = "$OUT" ] || cp "$IN" "$OUT"
zip -q -d "$OUT" "$NAME" 'META-INF/*.SF' 'META-INF/*.RSA' 'META-INF/*.DSA' 'META-INF/*.EC' \
    'META-INF/MANIFEST.MF' || true
STAGE=$(mktemp -d)
trap 'rm -rf "$STAGE"' EXIT
mkdir -p "$STAGE/$(dirname "$NAME")"
cp "$NEW" "$STAGE/$NAME"
LEVEL=-9; [ "$MODE" = store ] && LEVEL=-0
(cd "$STAGE" && zip -q $LEVEL "$OLDPWD/$OUT" "$NAME")
echo "replaced $NAME"
