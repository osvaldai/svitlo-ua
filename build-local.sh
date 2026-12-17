#!/usr/bin/env bash
# Command-line build; ECJ is used when only a JRE is available.
# Release signing: set SVITLO_KEYSTORE_PROPERTIES to a file with the lines
# storeFile=, storePassword=, keyAlias=, keyPassword= (no spaces around "=", no escapes;
# a relative storeFile is resolved from that file's directory). Without it the APK is test-signed.
set -euo pipefail
VERSION_CODE="${VERSION_CODE:-8}"
VERSION_NAME="${VERSION_NAME:-0.2.6}"
props="${SVITLO_KEYSTORE_PROPERTIES:-}"
if [ -n "$props" ]; then
  [ -r "$props" ] || { echo "Cannot read SVITLO_KEYSTORE_PROPERTIES file" >&2; exit 1; }
  props="$(realpath "$props")"
  prop() { grep -m1 "^$1=" "$props" | cut -d= -f2- | tr -d '\r' || true; }
  store_file="$(prop storeFile)"
  store_pass="$(prop storePassword)"
  key_alias="$(prop keyAlias)"
  key_pass="$(prop keyPassword)"
  [ -n "$store_file" ] && [ -n "$store_pass" ] && [ -n "$key_alias" ] && [ -n "$key_pass" ] ||
    { echo "Keystore properties need storeFile, storePassword, keyAlias and keyPassword" >&2; exit 1; }
  case "$store_file" in /*) ;; *) store_file="$(dirname "$props")/$store_file" ;; esac
  [ -r "$store_file" ] || { echo "Cannot read the keystore named by storeFile" >&2; exit 1; }
fi
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to Android SDK}"
bt="$ANDROID_HOME/build-tools/35.0.0"
android="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p build/local/{gen,classes,dex}
b=build/local
src=app/src/main
"$bt/aapt2" compile --dir "$src/res" -o "$b/res.zip"
python3 - "$src/AndroidManifest.xml" "$b/AndroidManifest.xml" "$VERSION_CODE" "$VERSION_NAME" <<'PY'
import sys
s=open(sys.argv[1]).read().replace('<manifest ','<manifest package="ua.osvald.svitlo" android:versionCode="%s" android:versionName="%s" ' % (sys.argv[3],sys.argv[4]),1)
s=s.replace('    <uses-permission','    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/>\n    <uses-permission',1)
open(sys.argv[2],'w').write(s)
PY
"$bt/aapt2" link -I "$android" --manifest "$b/AndroidManifest.xml" --java "$b/gen" --min-sdk-version 26 --target-sdk-version 34 -o "$b/base.apk" "$b/res.zip"
find "$src/java" app/src/offline/java "$b/gen" -name '*.java' > "$b/java.txt"
if command -v javac >/dev/null; then
  javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$android:$bt/core-lambda-stubs.jar" -d "$b/classes" @"$b/java.txt"
else
  : "${ECJ_JAR:?Set ECJ_JAR to Eclipse ECJ}"
  java -jar "$ECJ_JAR" -8 -proc:none -encoding UTF-8 -bootclasspath "$android:$bt/core-lambda-stubs.jar" -d "$b/classes" @"$b/java.txt"
fi
find "$b/classes" -name '*.class' > "$b/class.txt"
"$bt/d8" --min-api 26 --lib "$android" --output "$b/dex" @"$b/class.txt"
cp "$b/base.apk" "$b/unsigned.apk"
(cd "$b/dex"; zip -q -0 ../unsigned.apk classes*.dex)
"$bt/zipalign" -f 4 "$b/unsigned.apk" "$b/aligned.apk"
apk="$b/Svitlo-UA-$VERSION_NAME.apk"
if [ -n "$props" ]; then
  SVITLO_STORE_PASS="$store_pass" SVITLO_KEY_PASS="$key_pass" "$bt/apksigner" sign --ks "$store_file" --ks-key-alias "$key_alias" --ks-pass env:SVITLO_STORE_PASS --key-pass env:SVITLO_KEY_PASS --out "$apk" "$b/aligned.apk"
else
  echo "WARNING: SVITLO_KEYSTORE_PROPERTIES is not set; signing with a test key. This APK is NOT for release." >&2
  if [ ! -f "$b/test-signing.jks" ]; then
    keytool -genkeypair -storepass android -keypass android -alias androiddebugkey -dname 'CN=Svitlo MK Debug,O=Local Development,C=UA' -keystore "$b/test-signing.jks" -keyalg RSA -keysize 2048 -validity 10000
  fi
  "$bt/apksigner" sign --ks "$b/test-signing.jks" --ks-pass pass:android --key-pass pass:android --out "$apk" "$b/aligned.apk"
fi
"$bt/apksigner" verify --verbose "$apk"
