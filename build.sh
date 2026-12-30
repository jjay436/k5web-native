#!/bin/bash
# K5 写频 · 原生版 打包脚本（手工 aapt2 / javac / d8 / apksigner 链）
set -e
cd "$(dirname "$0")"

# 这四项可用环境变量覆盖，默认值只是原作者机器上的位置，换机器请自己指定
JDK=${JDK:-/home/user/dm32build/jdk17/bin}                     # 含 javac/java 的 JDK 17 bin 目录
BT=${BT:-/home/user/dm32build/bt34/android-14}                 # 含 aapt2/d8/zipalign/apksigner 的 build-tools 目录
AJAR=${AJAR:-/home/user/dm32build/sdk/platforms/android-35/android.jar}   # android.jar
USBSERIAL=${USBSERIAL:-/home/user/dm32build/usbserial/classes.jar}       # usb-serial-for-android 的 classes.jar
OUT=build
APK=dist/k5web-native.apk

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex" dist

echo "== aapt2 compile"
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"

echo "== aapt2 link"
"$BT/aapt2" link \
  -o "$OUT/base.apk" \
  -I "$AJAR" \
  --manifest AndroidManifest.xml \
  -A assets \
  --java "$OUT/gen" \
  --min-sdk-version 21 \
  --target-sdk-version 33 \
  --no-version-vectors \
  "$OUT/res.zip"

echo "== javac"
find src "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
"$JDK/javac" -source 8 -target 8 -encoding UTF-8 -nowarn \
  -cp "$AJAR:$USBSERIAL" -d "$OUT/classes" @"$OUT/sources.txt" 2>&1 | grep -v 'bootstrap class path' || true

echo "== d8"
"$JDK/java" -cp "$JDK/../lib/tools.jar" 2>/dev/null || true
D8="$BT/d8"
"$D8" --release --min-api 21 --lib "$AJAR" \
  --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class') "$USBSERIAL"

echo "== package"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex && cd ../..
# 保留对齐
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "== sign"
"$BT/apksigner" sign --ks k5web.keystore --ks-pass pass:android \
  --ks-key-alias k5web --key-pass pass:android \
  --out "$APK" "$OUT/aligned.apk"

ls -l "$APK"
