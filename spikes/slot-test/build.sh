#!/bin/bash
# Builds the spike with plain SDK tools. Output and the test signing key stay outside the repo.
set -e
cd "$(dirname "$0")"
export JAVA_TOOL_OPTIONS="-Xmx300m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -XX:MaxMetaspaceSize=160m -XX:CompressedClassSpaceSize=32m"
TOOLS=/e/AndroidDev
SDK=$TOOLS/sdk
BT=$SDK/build-tools/36.0.0
JAVA=$TOOLS/jdk/jdk-17.0.21.1+2/bin
JAR=E:/AndroidDev/sdk/platforms/android-36/android.jar
OUT=$TOOLS/build/slot-test
WOUT=E:/AndroidDev/build/slot-test
KEY=E:/AndroidDev/keys/spike.p12
# Shizuku API 13.1.5 (Apache-2.0), unpacked aars
L=E:/AndroidDev/libs/shizuku-13.1.5
LIBS="$L/x/api/classes.jar $L/x/provider/classes.jar $L/x/aidl/classes.jar $L/x/shared/classes.jar"
CP="$JAR;$(echo $LIBS | tr ' ' ';');$L/annotation.jar"
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/gen" "$TOOLS/keys"
[ -f "$TOOLS/keys/spike.p12" ] || "$JAVA/keytool" -genkeypair -keystore "$KEY" -storetype PKCS12 \
  -storepass android -alias spike -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Cardroid Spike"
"$BT/aapt2.exe" compile --dir res -o "$WOUT/res.zip"
"$BT/aapt2.exe" link -I "$JAR" --manifest AndroidManifest.xml --java "$WOUT/gen" -A assets -o "$WOUT/base.apk" "$WOUT/res.zip"
"$JAVA/javac" -encoding UTF-8 --release 11 -classpath "$CP" -d "$WOUT/classes" $(find src -name '*.java') $(find "$OUT/gen" -name '*.java' | sed 's#^/e/#E:/#')
"$JAVA/java" -cp E:/AndroidDev/sdk/build-tools/36.0.0/lib/d8.jar com.android.tools.r8.D8 \
  --min-api 30 --lib "$JAR" --classpath $L/annotation.jar --output "$WOUT" $LIBS $(find "$OUT/classes" -name '*.class' | sed 's#^/e/#E:/#')
( cd "$OUT" && "$JAVA/jar" uf base.apk classes.dex )
"$BT/zipalign.exe" -f 4 "$WOUT/base.apk" "$WOUT/aligned.apk"
"$JAVA/java" -jar E:/AndroidDev/sdk/build-tools/36.0.0/lib/apksigner.jar sign --ks "$KEY" \
  --ks-pass pass:android --out "$WOUT/slot-test.apk" "$WOUT/aligned.apk"
ls -l "$OUT/slot-test.apk"
