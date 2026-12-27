#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# Which new element may stand in for one an app drew again since read_screen (Redrawn.java), on a computer.
#   tools/redrawn-test.sh     needs a JDK (javac and java)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/screen/java/dev/nithish/wren/Redrawn.java tools/RedrawnTest.java
java -cp "$out" dev.nithish.wren.RedrawnTest
