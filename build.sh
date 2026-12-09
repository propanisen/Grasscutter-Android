#!/usr/bin/env bash
# Builds the second route: the official Genshin Impact 7.2.0 APK with LSPatch, our launcher
# module (server, AnimeGamesProxy settings, language) and AnimeGamesProxy embedded.
#
# Needs in apk/second-route/: xapk/ (the unpacked official XAPK), AnimeGamesProxy-release_4.6.apk
# and lspatch-v1.2-492-release.jar. Output: out/second-route/ (base APK + re-signed splits).
#
# Usage: ./build-second-route.sh
set -euo pipefail
cd "$(dirname "$0")"

SDK=${ANDROID_HOME:-/home/linuxbrew/.linuxbrew/share/android-commandlinetools}
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
JAR=$(ls -d "$SDK"/platforms/android-*/android.jar | sort -V | tail -1)
KS=keystore/grasscutter-android.jks
KS_PASS_FILE=keystore/password.txt
SR=apk
MOD=module
W=work
OUT=out

if [ ! -f "$SR/xapk/com.miHoYo.GenshinImpact.apk" ]; then
  XAPK=$(ls "$SR"/*.xapk 2>/dev/null | head -1 || true)
  [ -n "$XAPK" ] || { echo "missing the official XAPK in $SR/"; exit 1; }
  echo "== unpack $XAPK"
  mkdir -p "$SR/xapk"
  unzip -q -o "$XAPK" '*.apk' -d "$SR/xapk"
fi

# Downloads $2 to $1 unless it is there, then checks its SHA-256 against $3.
fetch() {
  if [ ! -f "$1" ]; then
    echo "== download $(basename "$1")"
    curl -fL --retry 3 -o "$1.part" "$2"
    mv "$1.part" "$1"
  fi
  echo "$3  $1" | sha256sum -c --quiet - || { echo "$1 is not the tested file"; exit 1; }
}
fetch "$SR/AnimeGamesProxy-release_4.6.apk" \
  https://github.com/Xuoos/AnimeGamesProxy/releases/download/4.6/AnimeGamesProxy-release_4.6.apk \
  7d275ba78ecbf1e0a3eac924407ae948e70e9bce93ea2d0df4a3719e4549d040
fetch "$SR/lspatch-v1.2-492-release.jar" \
  https://github.com/JingMatrix/LSPatch/releases/download/canary-492/lspatch-v1.2-492-release.jar \
  576e6ef5a9023b0ab585ef1427a10fd12c15dbb89e1483a6234e821d9163cb41

if [ ! -f "$KS" ]; then
  echo "== new signing key $KS"
  mkdir -p keystore
  [ -f "$KS_PASS_FILE" ] || head -c 24 /dev/urandom | base64 | tr -d '/+=' > "$KS_PASS_FILE"
  keytool -genkeypair -keystore "$KS" -alias grasscutter -keyalg RSA -keysize 2048 \
      -validity 10000 -dname "CN=Grasscutter Android" \
      -storepass "$(cat "$KS_PASS_FILE")" -keypass "$(cat "$KS_PASS_FILE")"
fi

for f in "$SR/xapk/com.miHoYo.GenshinImpact.apk" "$SR/AnimeGamesProxy-release_4.6.apk" \
         "$SR/lspatch-v1.2-492-release.jar" "$KS"; do
  [ -f "$f" ] || { echo "missing $f"; exit 1; }
done
rm -rf "$W" && rm -f "$OUT"/*.apk && mkdir -p "$W/stubs" "$W/classes" "$W/test" "$W/dex" "$W/res" "$OUT"

echo "== compile module"
javac --release 17 -encoding UTF-8 -cp "$JAR" -d "$W/stubs" $(find "$MOD/stubs" -name '*.java')
javac --release 17 -encoding UTF-8 -cp "$JAR:$W/stubs" -d "$W/classes" \
    $(find "$MOD/src" -name '*.java')
javac --release 17 -encoding UTF-8 -cp "$JAR:$W/classes" -d "$W/test" \
    $(find "$MOD/test" -name '*.java')
java -cp "$JAR:$W/classes:$W/test" org.grasscutter.launcher.LauncherTest

echo "== dex (the Xposed API stubs stay out, LSPatch provides the real one)"
"$BT/d8" --release --min-api 24 --lib "$JAR" --classpath "$W/stubs" --output "$W/dex" \
    $(find "$W/classes" -name '*.class')

echo "== module apk"
"$BT/aapt2" compile --dir "$MOD/res" -o "$W/res/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest "$MOD/AndroidManifest.xml" -A "$MOD/assets" \
    "$W/res/res.zip" -o "$W/module-unsigned.apk"
(cd "$W/dex" && zip -q -0 ../module-unsigned.apk classes.dex)
"$BT/zipalign" -P 16 -f 4 "$W/module-unsigned.apk" "$W/module-aligned.apk"
"$BT/apksigner" sign --ks "$KS" --ks-key-alias grasscutter --ks-pass "file:$KS_PASS_FILE" \
    --out "$W/grasscutter-launcher.apk" "$W/module-aligned.apk"

echo "== LSPatch: official base APK + our module + AnimeGamesProxy"
P=$(cat "$KS_PASS_FILE")
java -jar "$SR/lspatch-v1.2-492-release.jar" \
    -m "$W/grasscutter-launcher.apk" -m "$SR/AnimeGamesProxy-release_4.6.apk" \
    --cleartext -l 2 -k "$KS" "$P" grasscutter "$P" -o "$W/lspatch" -f \
    "$SR/xapk/com.miHoYo.GenshinImpact.apk"
cp "$W"/lspatch/*.apk "$OUT/com.miHoYo.GenshinImpact.apk"

echo "== re-sign the official splits with the same key"
for s in "$SR"/xapk/config.*.apk "$SR"/xapk/AssetBundles.apk; do
  [ -f "$s" ] || continue
  "$BT/apksigner" sign --ks "$KS" --ks-key-alias grasscutter --ks-pass "file:$KS_PASS_FILE" \
      --out "$OUT/$(basename "$s")" "$s"
done
rm -f "$OUT"/*.idsig
ls -la "$OUT"
echo "Install: adb install-multiple -r $OUT/*.apk"
