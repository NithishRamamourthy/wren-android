#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# Who may use the phone's own screen while a scheduled task works beside another chat (ScreenTurn), on a computer.
#   tools/screen-turn-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/ScreenTurn.java tools/ScreenTurnTest.java
java -cp "$out" dev.nithish.wren.ScreenTurnTest
