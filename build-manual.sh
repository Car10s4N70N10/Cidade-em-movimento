#!/bin/bash
# Compilação manual (sem Gradle) do Cidade em Movimento v1.5 nesta VM:
# o Gradle precisa de conexão TCP com o próprio daemon e o ambiente bloqueia
# esse tráfego; no Android Studio do PC o build normal (./gradlew assembleRelease)
# funciona. Aqui: aapt2 + kotlinc + d8 + zipalign + apksigner, assinando com a
# keystore original do projeto (keystore/), a mesma desde a v1.
set -e
export JAVA_HOME=$HOME/workspace/tools/jdk17
export PATH=$JAVA_HOME/bin:$PATH
SDK=$HOME/workspace/tools/android-sdk
BT=$SDK/build-tools/34.0.0
MAVEN=$HOME/workspace/tools/local-maven
PROJ=$(cd "$(dirname "$0")" && pwd)
PKG=com.crsoftware.cidadeemmovimento
B=/tmp/cidade-build
rm -rf $B; mkdir -p $B/{gen,classes,dex,apk}
STDLIB=$MAVEN/org/jetbrains/kotlin/kotlin-stdlib/1.9.24/kotlin-stdlib-1.9.24.jar
KOTLINC_JAR=$MAVEN/org/jetbrains/kotlin/kotlin-compiler-embeddable/1.9.24/kotlin-compiler-embeddable-1.9.24.jar
TROVE=$MAVEN/org/jetbrains/intellij/deps/trove4j/1.0.20200330/trove4j-1.0.20200330.jar
SCRIPT=$MAVEN/org/jetbrains/kotlin/kotlin-script-runtime/1.9.24/kotlin-script-runtime-1.9.24.jar
ANNOT=$MAVEN/org/jetbrains/annotations/23.0.0/annotations-23.0.0.jar

$BT/aapt2 compile --dir $PROJ/app/src/main/res -o $B/compiled-res.zip
sed 's|<manifest xmlns:android="http://schemas.android.com/apk/res/android">|<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.crsoftware.cidadeemmovimento">|' $PROJ/app/src/main/AndroidManifest.xml > $B/AndroidManifest.xml
$BT/aapt2 link -o $B/apk/base.apk --manifest $B/AndroidManifest.xml \
  --java $B/gen -I $SDK/platforms/android-34/android.jar --auto-add-overlay \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 6 --version-name 1.5 \
  $B/compiled-res.zip

# BuildConfig (no Gradle ele é gerado sozinho; aqui geramos igual)
mkdir -p $B/gen/com/crsoftware/cidadeemmovimento
cat > $B/gen/com/crsoftware/cidadeemmovimento/BuildConfig.java <<'EOF'
package com.crsoftware.cidadeemmovimento;
public final class BuildConfig {
    public static final boolean DEBUG = false;
    public static final String APPLICATION_ID = "com.crsoftware.cidadeemmovimento";
    public static final String BUILD_TYPE = "release";
    public static final int VERSION_CODE = 6;
    public static final String VERSION_NAME = "1.5";
}
EOF
javac -encoding UTF-8 -cp $SDK/platforms/android-34/android.jar -d $B/classes \
  $B/gen/com/crsoftware/cidadeemmovimento/R.java \
  $B/gen/com/crsoftware/cidadeemmovimento/BuildConfig.java

java -Xmx1024m -cp $KOTLINC_JAR:$STDLIB:$TROVE:$SCRIPT:$ANNOT \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 \
  -cp $SDK/platforms/android-34/android.jar:$STDLIB:$ANNOT:$B/classes \
  -d $B/classes $PROJ/app/src/main/java/com/crsoftware/cidadeemmovimento/*.kt

(cd $B/classes && jar cf $B/classes.jar .)
$BT/d8 --release --min-api 26 --lib $SDK/platforms/android-34/android.jar \
  --output $B/dex $B/classes.jar $STDLIB
cp $B/apk/base.apk $B/apk/unsigned.apk
(cd $B/dex && zip -q $B/apk/unsigned.apk classes*.dex)
$BT/zipalign -f -p 4 $B/apk/unsigned.apk $B/apk/aligned.apk
$BT/apksigner sign --ks $PROJ/keystore/cidade-em-movimento.keystore \
  --ks-pass "pass:$KEYSTORE_PASSWORD" --key-pass "pass:$KEYSTORE_PASSWORD" \
  --out $B/apk/cidade-em-movimento-v1-5.apk $B/apk/aligned.apk
$BT/apksigner verify --print-certs $B/apk/cidade-em-movimento-v1-5.apk
echo "APK OK: $B/apk/cidade-em-movimento-v1-5.apk"
ls -lh $B/apk/cidade-em-movimento-v1-5.apk
