#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What gives way in a chat when a card that waits doesn't fit its page (CardRoom), on a computer.
#   tools/card-room-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/CardRoom.java tools/CardRoomTest.java
java -cp "$out" dev.nithish.wren.CardRoomTest
