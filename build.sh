#!/usr/bin/env bash
set -e
ROOT="$(cd "$(dirname "$0")" && pwd)"
# Requirements: JDK 17+, Android SDK platform 34, build-tools 34.0.0
# Configure via JAVA_HOME and ANDROID_HOME (or ANDROID_SDK_ROOT).
if [ -n "$JAVA_HOME" ]; then
  JDK="$JAVA_HOME/bin"
else
  JDK="$(dirname "$(command -v javac 2>/dev/null || true)")"
fi
[ -n "$JDK" ] && [ -x "$JDK/javac" -o -f "$JDK/javac.exe" ] || { echo "JDK 17+ required (set JAVA_HOME)"; exit 1; }
SDK="${ANDROID_HOME:-$ANDROID_SDK_ROOT}"
[ -n "$SDK" ] || { echo "Android SDK required (set ANDROID_HOME)"; exit 1; }
AJ="$SDK/platforms/android-34/android.jar"
BT="$SDK/build-tools/34.0.0"
AAPT2="$BT/aapt2"; [ -f "$AAPT2.exe" ] && AAPT2="$AAPT2.exe"
ZIPALIGN="$BT/zipalign"; [ -f "$ZIPALIGN.exe" ] && ZIPALIGN="$ZIPALIGN.exe"
export PATH="$JDK:$PATH"
cd "$ROOT"

rm -rf build/daemon_classes build/daemon_dex build/classes build/dex build/unaligned.apk build/aligned.apk
mkdir -p build/daemon_classes build/daemon_dex build/classes build/dex

# 1. root daemon dex -> assets/daemon.dex
find src/com/taixu/core/daemon -name '*.java' > build/daemon_sources.txt
javac -encoding UTF-8 -g:none -source 1.8 -target 1.8 -cp "$AJ" -d build/daemon_classes @build/daemon_sources.txt 2>build/daemon_javac.log || (grep -v "警告\|warning" build/daemon_javac.log; exit 1)
(cd build/daemon_classes && java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib "$AJ" --output ../daemon_dex $(find . -name '*.class' | sed 's|^\./||')) 2>&1 | grep -v -i warning || true
cp build/daemon_dex/classes.dex assets/daemon.dex

# 2. launcher APK dex
find src/com/taixu/core -maxdepth 1 -name '*.java' > build/sources.txt
javac -encoding UTF-8 -g:none -source 1.8 -target 1.8 -cp "$AJ" -d build/classes @build/sources.txt 2>build/javac.log || (grep -v "警告\|warning" build/javac.log; exit 1)
CLASSES=$(cd build/classes && find . -name '*.class' | sed 's|^\./||')
(cd build/classes && java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib "$AJ" --output ../dex $CLASSES) 2>&1 | grep -v -i warning || true

# 3. package with bundled assets
"$AAPT2" link -o build/unaligned.apk --manifest AndroidManifest.xml -A assets -I "$AJ" --min-sdk-version 26 --target-sdk-version 34
python - <<'PY'
import zipfile
z = zipfile.ZipFile('build/unaligned.apk', 'a')
z.write('build/dex/classes.dex', 'classes.dex')
z.close()
PY
if [ ! -f taixu.keystore ]; then
  keytool -genkeypair -keystore taixu.keystore -storepass android -keypass android -alias taixu -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=taixu,O=Taixu,C=CN" >/dev/null 2>&1
fi
"$ZIPALIGN" -f -p 4 build/unaligned.apk build/aligned.apk
java -jar "$BT/lib/apksigner.jar" sign --ks taixu.keystore --ks-pass pass:android --key-pass pass:android --v1-signing-enabled true --v2-signing-enabled true --out taixu.apk build/aligned.apk
ls -la taixu.apk
