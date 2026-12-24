#!/bin/bash
# "build.sh debug" makes a debuggable build.
# Builds AmpHelper.apk from Git Bash on Windows, without Gradle. Needs JDK 21, and Android SDK build-tools 36.1.0 and platform 36.
set -e
cd "$(dirname "$0")"
SDK=$(cygpath -m "$LOCALAPPDATA/Android/Sdk"); BT=$SDK/build-tools/36.1.0; AJ=$SDK/platforms/android-36/android.jar
export JAVA_HOME="${JAVA_HOME:-C:/Program Files/Java/jdk-21}"; J="$JAVA_HOME/bin"
O=$(cygpath -m "$(mktemp -d)")
"$BT/aapt2.exe" compile --dir res -o "$O/res.zip"
"$BT/aapt2.exe" link $([ "$1" = debug ] && echo --debug-mode) --java "$O/gen" "$O/res.zip" -o "$O/base.apk" -I "$AJ" --manifest AndroidManifest.xml
"$J/javac" --release 17 -Xlint:-options -cp "$AJ" -d "$O/cls" src/local/alpine/amphelper/*.java "$O"/gen/local/alpine/amphelper/R.java
"$J/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --lib "$AJ" --min-api 33 --output "$O" $(find "$O/cls" -name '*.class')
(cd "$O" && "$J/jar" uf base.apk classes.dex)
"$BT/zipalign.exe" -f 4 "$O/base.apk" "$O/aligned.apk"
KS=$(cygpath -m "$USERPROFILE/Tools")/amptest-debug.keystore; mkdir -p "$(dirname "$KS")"
[ -f "$KS" ] || "$J/keytool" -genkeypair -keystore "$KS" -storepass android -keypass android -alias debug -keyalg RSA -validity 10000 -dname "CN=Local Test" 2>/dev/null
"$J/java" -jar "$BT/lib/apksigner.jar" sign --ks "$KS" --ks-pass pass:android --out AmpHelper.apk "$O/aligned.apk"
rm -f AmpHelper.apk.idsig
"$J/java" -jar "$BT/lib/apksigner.jar" verify AmpHelper.apk && ls -l AmpHelper.apk
