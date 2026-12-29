#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export PATH="${JAVA_HOME:?}/bin:${ANDROID_HOME:?}/build-tools/36.0.0:$PATH"
jar=$ANDROID_HOME/platforms/android-35/android.jar
mkdir -p out
if [ ! -s out/libsyncthingnative.so ]; then bash engine.sh; fi
mode=${1:-debug}
case "$mode" in debug|release|fixture) ;; *) exit 2;; esac
target=out/$mode
if [ -d "$target" ]; then find "$target" -depth -delete; fi
mkdir -p "$target"/{classes,lib/arm64-v8a,assets}
cp out/libsyncthingnative.so "$target/lib/arm64-v8a/"
cp Manifest.in "$target/AndroidManifest.xml"
cp LICENSE NOTICE.md "$target/assets/"
cp -r licenses "$target/assets/"
extra=()
if [[ "$mode" == fixture ]]; then
 sed -i 's/package="app.syncshelf.android"/package="app.syncshelf.android.fixture"/;s/="\.Main"/="app.syncshelf.android.Main"/;s/android.preview/android.fixture.preview/;s/debuggable="false"/debuggable="true"/;s@</manifest>@<instrumentation android:name="app.syncshelf.android.Probe" android:targetPackage="app.syncshelf.android.fixture"/></manifest>@' "$target/AndroidManifest.xml"
 extra=(test/Probe.java)
fi
aapt2 compile --dir res -o "$target/res.zip"
aapt2 link -o "$target/base.apk" -I "$jar" --manifest "$target/AndroidManifest.xml" --java "$target" --custom-package app.syncshelf.android -A "$target/assets" "$target/res.zip"
javac --release 17 -cp "$jar" -d "$target/classes" src/*.java "$target/app/syncshelf/android/R.java" "${extra[@]}"
d8 --min-api 30 --lib "$jar" --output "$target" "$target"/classes/app/syncshelf/android/*.class
(cd "$target"; zip -q base.apk classes.dex lib/arm64-v8a/libsyncthingnative.so)
zipalign -P 16 -f 4 "$target/base.apk" "$target/aligned.apk"
if [[ "$mode" == release ]]; then
  key=${SYNCSHELF_KEYSTORE:?}
  pass=file:${SYNCSHELF_PASSWORD_FILE:?}
else
  key=out/debug.jks
  pass=pass:android
  if [ ! -f "$key" ]; then
    keytool -genkeypair -keystore "$key" -storepass android -alias debug -keyalg RSA -dname CN=Debug -validity 3650
  fi
fi
apksigner sign --ks "$key" --ks-pass "$pass" --out "out/$mode.apk" "$target/aligned.apk"
apksigner verify "out/$mode.apk"
