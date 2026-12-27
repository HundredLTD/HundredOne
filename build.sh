#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:?}
export PATH="$sdk/build-tools/35.0.0:$PATH"
jar="$sdk/platforms/android-35/android.jar"
mkdir -p build
cd build
mkdir -p assets
test -f assets/geoip.dat || curl -fLsS https://github.com/v2fly/geoip/releases/download/202612050636/geoip.dat -o assets/geoip.dat
test -f assets/geosite.dat || curl -fLsS https://github.com/v2fly/domain-list-community/releases/download/20261225104325/dlc.dat -o assets/geosite.dat
echo 'abfb82e23d03573848fd58c2504813a95ad409abec6e2b234f287a69bae54579  assets/geoip.dat' | sha256sum -c -
echo '34559bed1abe78fe55c7955ff2394a05475f901e4504302e216128649b650ad7  assets/geosite.dat' | sha256sum -c -
test -f zxing.jar || curl -fLsS https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar -o zxing.jar
echo '8d8064c1636fdaef7189dd9055c7d59950a8940a12f2293956446ec3c109fd82  zxing.jar' | sha256sum -c -
test -f lib.aar || curl -fLsS https://github.com/2dust/AndroidLibXrayLite/releases/download/v26.12.22/libv2ray.aar -o lib.aar
echo '6dd2e2a0d7a07713790b96109020667594db920153c5a0e924a7dbfa166330e0  lib.aar' | sha256sum -c -
for arch in arm64 amd64; do
  test -f android-$arch.tgz || curl -fLsS "https://github.com/SagerNet/sing-box/releases/download/v1.14.11/sing-box-1.14.11-android-$arch.tar.gz" -o android-$arch.tgz
done
echo '04aa5868820357d39117ae30ac895651338947fa8d4b1c200206ece192258406  android-arm64.tgz
7b19a2b181be2aca66cb909ec45516b61f7057b08554487fab1d0328a0fd56da  android-amd64.tgz' | sha256sum -c -
tar xOf android-arm64.tgz sing-box-1.14.11-android-arm64/LICENSE > assets/sing-box-LICENSE.txt
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
base=$(pwd)
cd "$tmp"
if [ "${ARM64_ONLY:-0}" = "1" ]; then
  unzip -q "$base/lib.aar" classes.jar 'jni/arm64-v8a/*'
else
  unzip -q "$base/lib.aar" classes.jar 'jni/arm64-v8a/*' 'jni/x86_64/*'
fi
mv jni lib
tar xOf "$base/android-arm64.tgz" sing-box-1.14.11-android-arm64/sing-box > lib/arm64-v8a/libsingbox.so
if [ "${ARM64_ONLY:-0}" != "1" ]; then tar xOf "$base/android-amd64.tgz" sing-box-1.14.11-android-amd64/sing-box > lib/x86_64/libsingbox.so; fi
chmod 755 lib/*/libsingbox.so
mkdir gen out
aapt package -f -A "$base/assets" -M "$base/../AndroidManifest.xml" -S "$base/../res" -I "$jar" -J gen -m -F raw.apk
javac --release 8 -encoding UTF-8 -cp "$jar:classes.jar:$base/zxing.jar" -d out "$base"/../src/*.java gen/work/hund/one/R.java
d8 --min-api 28 --lib "$jar" classes.jar "$base/zxing.jar" out/work/hund/one/*.class
zip -q9r raw.apk classes.dex lib
zipalign -f 4 raw.apk aligned.apk
test -f "$base/test.jks" || keytool -genkeypair -keystore "$base/test.jks" -storepass android -alias debug -keyalg RSA -validity 3650 -dname CN=HundredTest
if [ -n "${HUNDRED_KS:-}" ]; then
  apksigner sign --ks "$HUNDRED_KS" --ks-pass "env:HUNDRED_KS_PASS" --ks-key-alias "${HUNDRED_KEY_ALIAS:-hundredone}" --key-pass "env:HUNDRED_KEY_PASS" --out "$base/HundredOne.apk" aligned.apk
else
  apksigner sign --ks "$base/test.jks" --ks-pass pass:android --out "$base/HundredOne.apk" aligned.apk
fi
apksigner verify "$base/HundredOne.apk"
