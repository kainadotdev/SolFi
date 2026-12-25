#!/bin/bash
# Build manual do SolFi Android (sem Gradle).
# Requer: JDK 17, Android SDK platform 34 e build-tools 34.0.0.
# Uso: JAVA_HOME=/caminho/jdk ANDROID_HOME=/caminho/sdk ./build.sh
set -euo pipefail
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ]; then echo "Defina ANDROID_HOME"; exit 1; fi
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-34/android.jar"
PROJ="$(cd "$(dirname "$0")" && pwd)"
cd "$PROJ"

rm -rf build
mkdir -p build/gen build/classes build/dex

aapt2 compile --dir res -o build/res.zip
aapt2 link -o build/base.apk -I "$PLATFORM" --manifest AndroidManifest.xml -A assets \
  --java build/gen --min-sdk-version 24 --target-sdk-version 34 \
  --auto-add-overlay build/res.zip
find src build/gen -name '*.java' > build/sources.txt
javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options \
  -bootclasspath "$PLATFORM" -classpath "$PLATFORM" -d build/classes @build/sources.txt
find build/classes -name '*.class' > build/classes.txt
d8 --release --lib "$PLATFORM" --min-api 24 --output build/dex @build/classes.txt
cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q -u ../unsigned.apk classes.dex)
zipalign -f 4 build/unsigned.apk build/aligned.apk
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
fi
apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out build/solfi.apk build/aligned.apk
apksigner verify --verbose build/solfi.apk | head -8
ls -lh build/solfi.apk
