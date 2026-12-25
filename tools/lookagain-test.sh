#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# When Wren MCP looks at the screen once more before it refuses a touch (LookAgain), on a computer: once, not after a
# question or a touch, and not when the app in front is busy.
#   tools/lookagain-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/screen/java/dev/nithish/wren/LookAgain.java tools/LookAgainTest.java
java -cp "$out" dev.nithish.wren.LookAgainTest
