#!/usr/bin/env bash
# The speed check's sums (SpeedRun): what each part of a request is counted as, and the summary, which holds no words.
#   tools/speed-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/SpeedRun.java tools/SpeedTest.java
java -cp "$out" dev.nithish.wren.SpeedTest
