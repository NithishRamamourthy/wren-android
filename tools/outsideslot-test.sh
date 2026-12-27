#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# The names a paired computer's sessions give their hidden screens (OutsideSlot, #213): the key, the limit, a freed place,
# and the minute after a Stop.
#   tools/outsideslot-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/OutsideSlot.java tools/OutsideSlotTest.java
java -cp "$out" dev.nithish.wren.OutsideSlotTest
