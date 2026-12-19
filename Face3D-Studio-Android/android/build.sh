#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
BT=${BT:-"$PWD/sdk/android-15"}
API=${API:-"$PWD/sdk/android-35/android.jar"}
mkdir -p out/classes out/assets out/dex
"$BT/aapt2" compile --dir android/res -o out/res.zip
"$BT/aapt2" link -I "$API" --manifest android/AndroidManifest.xml -o out/base.apk out/res.zip
if [ -f sdk/ecj.jar ]; then
 java -jar sdk/ecj.jar -proc:none -1.8 -classpath "$API" -d out/classes android/MainActivity.java
else
 javac -source 8 -target 8 -classpath "$API" -d out/classes android/MainActivity.java
fi
"$BT/d8" --min-api 26 --lib "$API" --output out/dex out/classes/studio/face3d/local/*.class
python android/assets.py
"$BT/zipalign" -f -p 4 out/base.apk out/aligned.apk
if [ ! -f out/key.p12 ]; then
  openssl rand -hex 32 >out/keypass
  chmod 600 out/keypass
  keytool -genkeypair -keystore out/key.p12 -alias studio -storepass:file out/keypass -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Face3D Studio Local"
fi
"$BT/apksigner" sign --ks out/key.p12 --ks-pass file:out/keypass --out Face3D-Studio.apk out/aligned.apk
"$BT/apksigner" verify --verbose --print-certs Face3D-Studio.apk
"$BT/aapt2" dump badging Face3D-Studio.apk | head -18
