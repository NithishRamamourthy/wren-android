#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# The first unlock of the day with an earliest time (FirstUnlock): which unlock counts, and what a changed time does.
#   tools/unlock-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/FirstUnlock.java tools/UnlockTest.java
java -cp "$out" dev.nithish.wren.UnlockTest
