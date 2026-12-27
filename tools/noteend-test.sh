#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What becomes of messages the user added while the agent worked (NoteEnd), on a computer: after Stop, after Send now,
# after a run that ended by itself or that Auto hands on, and where Send now is offered.
#   tools/noteend-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/NoteEnd.java tools/NoteEndTest.java
java -cp "$out" dev.nithish.wren.NoteEndTest
