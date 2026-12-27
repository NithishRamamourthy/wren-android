#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# The redraw held while a finger is on a screen (TouchHold): never under the finger, always after it, and after its tap.
#   tools/touchhold-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/TouchHold.java tools/TouchHoldTest.java
java -cp "$out" dev.nithish.wren.TouchHoldTest
