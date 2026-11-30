#!/bin/bash
# Builds the spike with plain SDK tools. Output and the test signing key stay outside the repo.
set -e
cd "$(dirname "$0")"
export JAVA_TOOL_OPTIONS="-Xmx160m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=32m -XX:MaxMetaspaceSize=96m -XX:CompressedClassSpaceSize=32m"
TOOLS=/e/AndroidDev
SDK=$TOOLS/sdk
BT=$SDK/build-tools/36.0.0
JAVA=$TOOLS/jdk/jdk-17.0.21.1+2/bin
JAR=E:/AndroidDev/sdk/platforms/android-36/android.jar
OUT=$TOOLS/build/media-card
WOUT=E:/AndroidDev/build/media-card
KEY=E:/AndroidDev/keys/spike.p12
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/gen" "$TOOLS/keys"
[ -f "$TOOLS/keys/spike.p12" ] || "$JAVA/keytool" -genkeypair -keystore "$KEY" -storetype PKCS12 \
  -storepass android -alias spike -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Cardroid Spike"
"$BT/aapt2.exe" compile --dir res -o "$WOUT/res.zip"
"$BT/aapt2.exe" link -I "$JAR" --manifest AndroidManifest.xml --java "$WOUT/gen" -o "$WOUT/base.apk" "$WOUT/res.zip"
"$JAVA/javac" -encoding UTF-8 --release 11 -classpath "$JAR" -d "$WOUT/classes" $(find src -name '*.java') $(find "$OUT/gen" -name '*.java' | sed 's#^/e/#E:/#')
"$JAVA/java" -cp E:/AndroidDev/sdk/build-tools/36.0.0/lib/d8.jar com.android.tools.r8.D8 \
  --min-api 30 --lib "$JAR" --output "$WOUT" $(find "$OUT/classes" -name '*.class' | sed 's#^/e/#E:/#')
( cd "$OUT" && "$JAVA/jar" uf base.apk classes.dex )
"$BT/zipalign.exe" -f 4 "$WOUT/base.apk" "$WOUT/aligned.apk"
"$JAVA/java" -jar E:/AndroidDev/sdk/build-tools/36.0.0/lib/apksigner.jar sign --ks "$KEY" \
  --ks-pass pass:android --out "$WOUT/spike.apk" "$WOUT/aligned.apk"
ls -l "$OUT/spike.apk"
