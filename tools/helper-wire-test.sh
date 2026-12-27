#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What Wren and background mode's helper say to each other (HelperWire), both ends on a computer: neither does anything
# for, or believes, somebody who doesn't know the key, and the key is never sent.
#   tools/helper-wire-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/full/java/dev/nithish/wren/HelperWire.java tools/HelperWireTest.java
java -Dfile.encoding=UTF-8 -cp "$out" dev.nithish.wren.HelperWireTest
