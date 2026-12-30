#!/usr/bin/env bash
# How George says what is written, on a computer: numbers, names, files, other languages.
#   tools/english-test.sh [folder of kokoro-multi-lang-v1_0]     needs a JDK
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/English.java tools/EnglishTest.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$out" dev.nithish.wren.EnglishTest "$@"
