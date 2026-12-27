#!/usr/bin/env bash
# Puts org.json where some tests take it from: ${XDG_CACHE_HOME:-~/.cache}/wren-tests/json-20240303.jar. Neither Java nor
# android.jar's stubs have a working one, so it comes from Maven Central, checked by its SHA-256. Only for the tests.
set -eu
sum=3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed
cache=${XDG_CACHE_HOME:-$HOME/.cache}/wren-tests
jar=$cache/json-20240303.jar
right() { echo "$sum  $1" | sha256sum -c - >/dev/null 2>&1; }
right "$jar" && exit 0
mkdir -p "$cache"
new=$(mktemp "$cache/new.XXXXXX")
trap 'rm -f "$new"' EXIT
curl -fsSL -o "$new" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
right "$new" || { echo "org.json from Maven Central isn't the file the tests know" >&2; exit 1; }
mv "$new" "$jar"
