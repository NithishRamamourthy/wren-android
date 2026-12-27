#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# When Wren may send something to its own server's port, and when another app had that port (PortHold).
#   tools/port-hold-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/PortHold.java tools/PortHoldTest.java
java -cp "$out" dev.nithish.wren.PortHoldTest
