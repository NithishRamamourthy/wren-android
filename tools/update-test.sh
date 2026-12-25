#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# An agent's update or install: the share, the bytes, the speed and "waiting" Wren shows, from what the update printed.
#   tools/update-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/UpdateProgress.java tools/UpdateTest.java
java -cp "$out" dev.nithish.wren.UpdateTest
