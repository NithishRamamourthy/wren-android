#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# How the chat's live window reads commands, changes and outputs (WorkText.java), on a computer.
#   tools/work-test.sh     needs a JDK (javac and java)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/WorkText.java tools/WorkTextTest.java
java -cp "$out" dev.nithish.wren.WorkTextTest
