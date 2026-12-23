#!/bin/sh
# Builds a version with no starter data and puts it, with version.json, into release/ of a checkout
# of the public repository. Commit and push that checkout and every installed app offers it.
# Usage: ./publish.sh <versionCode> <keystore> <checkout> "<what changed>"
set -eu
CODE=$1 KEY=$2 TO=$(realpath "$3") NOTES=$4
REPO=${UPDATE_REPO-rathore97aditya/our-wedding-app}
cd "$(dirname "$0")"
sh build.sh "$CODE" "$KEY"
mkdir -p "$TO/release"
rm -f "$TO"/release/*.apk
cp build/our-wedding.apk "$TO/release/our-wedding-$CODE.apk"
SHA=$(sha256sum build/our-wedding.apk | cut -d' ' -f1)
jq -n --argjson code "$CODE" --arg name "1.0.$CODE" --arg sha "$SHA" --arg notes "$NOTES" \
    --arg url "https://raw.githubusercontent.com/$REPO/main/release/our-wedding-$CODE.apk" \
    '{versionCode: $code, versionName: $name, apkUrl: $url, sha256: $sha, notes: $notes}' > "$TO/release/version.json"
cat "$TO/release/version.json"
