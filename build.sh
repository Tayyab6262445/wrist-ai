#!/bin/bash
# Needs: aapt dalvik-exchange zipalign apksigner libandroid-23-java default-jdk-headless (Debian/Ubuntu)
set -e
cd "$(dirname "$0")"
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
NEW=${ANDROID_NEW:-../sdk/a36.jar} # android.jar of Android 14 or newer, only for Health.java
rm -rf out;mkdir -p out/gen out/cls
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -I "$JAR" -F out/a.apk
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR" -d out/cls -sourcepath /nonexistent $(find src out/gen -name '*.java' ! -name Health.java) stub/Health.java
rm out/cls/com/alphabyte/wristai/Health*.class
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$NEW" -cp out/cls -d out/cls src/com/alphabyte/wristai/Health.java
dalvik-exchange --dex --min-sdk-version=24 --output=out/classes.dex out/cls
(cd out && aapt add a.apk classes.dex >/dev/null)
zipalign -f 4 out/a.apk out/b.apk
# key.jks and key.pass are private and never go into git. Updates only install when signed with the same key.
[ -f key.pass ]||head -c 18 /dev/urandom|base64 >key.pass
[ -f key.jks ]||keytool -genkeypair -keystore key.jks -storepass:file key.pass -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname CN=WristAI
apksigner sign --ks key.jks --ks-pass file:key.pass --min-sdk-version 24 --out Wrist_AI.apk out/b.apk
