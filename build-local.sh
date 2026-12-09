#!/usr/bin/env bash
# Alternative debug build; ECJ is used when only a JRE is available.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to Android SDK}"
bt="$ANDROID_HOME/build-tools/35.0.0"
android="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p build/local/{gen,classes,dex}
b=build/local
src=app/src/main
"$bt/aapt2" compile --dir "$src/res" -o "$b/res.zip"
python3 - "$src/AndroidManifest.xml" "$b/AndroidManifest.xml" <<'PY'
import sys
s=open(sys.argv[1]).read().replace('<manifest ','<manifest package="ua.osvald.svitlo" android:versionCode="7" android:versionName="0.2.5" ',1)
s=s.replace('    <uses-permission','    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/>\n    <uses-permission',1)
open(sys.argv[2],'w').write(s)
PY
"$bt/aapt2" link -I "$android" --manifest "$b/AndroidManifest.xml" --java "$b/gen" --min-sdk-version 26 --target-sdk-version 34 -o "$b/base.apk" "$b/res.zip"
find "$src/java" "$b/gen" -name '*.java' > "$b/java.txt"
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
if [ ! -f "$b/test-signing.jks" ]; then
  keytool -genkeypair -storepass android -keypass android -alias androiddebugkey -dname 'CN=Svitlo MK Debug,O=Local Development,C=UA' -keystore "$b/test-signing.jks" -keyalg RSA -keysize 2048 -validity 10000
fi
"$bt/apksigner" sign --ks "$b/test-signing.jks" --ks-pass pass:android --key-pass pass:android --out "$b/Svitlo-UA-0.2.5.apk" "$b/aligned.apk"
"$bt/apksigner" verify --verbose "$b/Svitlo-UA-0.2.5.apk"
