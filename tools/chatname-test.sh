#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# A chat's name from what the small-jobs model answered: a short plain line, or none.
#   tools/chatname-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/ChatName.java tools/ChatNameTest.java
java -cp "$out" dev.nithish.wren.ChatNameTest
