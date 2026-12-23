#!/bin/sh
# Builds the APK with Ubuntu's Android tools (no Android Studio, no Gradle).
#   sudo apt-get install aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
# Usage: ./build.sh <versionCode> <keystore> [seed.json]
# The seed (your own functions and tasks) and the signing key stay outside the source tree.
set -eu
CODE=$1 KEY=$(realpath "$2") SEED=""
[ $# -ge 3 ] && SEED=$(realpath "$3")
cd "$(dirname "$0")"
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
OUT=build
rm -rf "$OUT" && mkdir -p "$OUT/classes" "$OUT/assets"
[ -z "$SEED" ] || cp "$SEED" "$OUT/assets/seed.json"
# The public repository the app looks in for newer versions. "none" builds without the check.
REPO=${UPDATE_REPO-rathore97aditya/our-wedding-app}
sed "s|\${updateRepo}|$REPO|" app/src/main/AndroidManifest.xml > "$OUT/AndroidManifest.xml"
aapt2 compile --dir app/src/main/res -o "$OUT/res.zip"
aapt2 link -I "$JAR" --manifest "$OUT/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 34 \
    --version-code "$CODE" --version-name "1.0.$CODE" --java "$OUT/gen" -A "$OUT/assets" \
    -o "$OUT/unaligned.apk" "$OUT/res.zip"
# Java 8 syntax without lambdas: dalvik-exchange cannot turn those into Android code.
javac -source 8 -target 8 -encoding UTF-8 -nowarn -bootclasspath "$JAR" -d "$OUT/classes" \
    $(find app/src/main/java -name '*.java') $(find "$OUT/gen" -name R.java)
if javap -c -p $(find "$OUT/classes" -name '*.class') | grep -q invokedynamic; then
    echo "A lambda or method reference slipped in; use an anonymous class." >&2; exit 1
fi
dalvik-exchange --dex --min-sdk-version=26 --output="$OUT/classes.dex" "$OUT/classes"
(cd "$OUT" && zip -q unaligned.apk classes.dex)
zipalign -f 4 "$OUT/unaligned.apk" "$OUT/aligned.apk"
apksigner sign --ks "$KEY" --ks-pass pass:android --out "$OUT/our-wedding.apk" "$OUT/aligned.apk"
apksigner verify "$OUT/our-wedding.apk"
ls -l "$OUT/our-wedding.apk"
