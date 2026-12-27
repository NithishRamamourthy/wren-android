#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What still comes of a chat's run that is over (RunEnds), on a computer: it doesn't stop or end the next one.
#   tools/runends-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/RunEnds.java tools/RunEndsTest.java
java -cp "$out" dev.nithish.wren.RunEndsTest
