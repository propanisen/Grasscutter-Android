#!/usr/bin/env bash
# For developers: builds module/grasscutter-launcher.apk from module/src. Players do not need
# this; the repository holds the built module. Needs the Android SDK (build-tools, a platform).
#
# Usage: module/build-module.sh
set -euo pipefail
cd "$(dirname "$0")/.."

SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
JAR=$(ls -d "$SDK"/platforms/android-*/android.jar | sort -V | tail -1)
KS=keystore/grasscutter-android.jks
KS_PASS_FILE=keystore/password.txt
MOD=module
W=apk/build/module

if [ ! -f "$KS" ]; then
  echo "== new signing key $KS"
  mkdir -p keystore
  [ -f "$KS_PASS_FILE" ] || head -c 18 /dev/urandom | base64 | tr '/+' '_-' | tr -d '=' > "$KS_PASS_FILE"
  keytool -genkeypair -keystore "$KS" -storetype PKCS12 -alias grasscutter -keyalg RSA \
      -keysize 2048 -validity 10000 -dname "CN=Grasscutter Android" \
      -storepass "$(cat "$KS_PASS_FILE")" -keypass "$(cat "$KS_PASS_FILE")"
fi
rm -rf "$W" && mkdir -p "$W/stubs" "$W/classes" "$W/test" "$W/dex" "$W/res"

echo "== compile module"
javac --release 17 -encoding UTF-8 -cp "$JAR" -d "$W/stubs" $(find "$MOD/stubs" -name '*.java')
javac --release 17 -encoding UTF-8 -cp "$JAR:$W/stubs" -d "$W/classes" \
    $(find "$MOD/src" -name '*.java')
javac --release 17 -encoding UTF-8 -cp "$JAR:$W/classes" -d "$W/test" \
    $(find "$MOD/test" -name '*.java')
java -cp "$JAR:$W/stubs:$W/classes:$W/test" org.grasscutter.launcher.LauncherTest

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
    --out "$MOD/grasscutter-launcher.apk" "$W/module-aligned.apk"

rm -f "$MOD"/*.idsig
echo "Built $MOD/grasscutter-launcher.apk"
