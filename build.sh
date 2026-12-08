#!/usr/bin/env bash
# Builds the Grasscutter Android APK from the YuukiPS 7.2 clone APK.
#
# Only classes5.dex is replaced: it holds the patch classes the clone's game code calls
# (com.yuuki.patch.*). Our classes ask for the Grasscutter server and send every HoYoverse
# address there. The game code and the native key swap (libyuukiverifyfix.so) stay as they are.
#
# Usage: ./build.sh [input.apk] [output.apk]
set -euo pipefail
cd "$(dirname "$0")"

IN=${1:-apk/720GI_OS_Clone_V3.apk}
OUT=${2:-out/Grasscutter-Android-7.2.0.apk}
SDK=${ANDROID_HOME:-/home/linuxbrew/.linuxbrew/share/android-commandlinetools}
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
JAR=$(ls -d "$SDK"/platforms/android-*/android.jar | sort -V | tail -1)
KS=keystore/grasscutter-android.jks
KS_PASS_FILE=keystore/password.txt

rm -rf work/build && mkdir -p work/build/classes work/build/dex work/build/test "$(dirname "$OUT")"

echo "== compile"
javac --release 17 -cp "$JAR" -d work/build/classes $(find patch/src -name '*.java')
javac --release 17 -cp "$JAR:work/build/classes" -d work/build/test patch/test/*.java
java -cp "$JAR:work/build/classes:work/build/test" com.yuuki.patch.UrlHookTest

echo "== dex"
"$BT/d8" --release --min-api 24 --lib "$JAR" --output work/build/dex \
    $(find work/build/classes -name '*.class')

echo "== repack"
tools/replace_entry.sh "$IN" work/build/unsigned.apk classes5.dex work/build/dex/classes.dex
unzip -p "$IN" resources.arsc > work/build/resources.in.arsc 2>/dev/null || true
python3 -I tools/rename_label.py work/build/resources.in.arsc work/build/resources.arsc YuukiGI Grasscutter
tools/replace_entry.sh work/build/unsigned.apk work/build/unsigned.apk resources.arsc work/build/resources.arsc store

echo "== align"
"$BT/zipalign" -P 16 -f 4 work/build/unsigned.apk work/build/aligned.apk

if [ ! -f "$KS" ]; then
  echo "== new signing key $KS"
  mkdir -p keystore
  [ -f "$KS_PASS_FILE" ] || head -c 24 /dev/urandom | base64 | tr -d '/+=' > "$KS_PASS_FILE"
  keytool -genkeypair -keystore "$KS" -alias grasscutter -keyalg RSA -keysize 2048 \
      -validity 10000 -dname "CN=Grasscutter Android" \
      -storepass "$(cat "$KS_PASS_FILE")" -keypass "$(cat "$KS_PASS_FILE")"
fi

echo "== sign"
"$BT/apksigner" sign --ks "$KS" --ks-key-alias grasscutter \
    --ks-pass "file:$KS_PASS_FILE" \
    --out "$OUT" work/build/aligned.apk
"$BT/apksigner" verify "$OUT"
rm -f work/build/unsigned.apk work/build/aligned.apk
echo "Built $OUT"
