#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What a watch and the phone say to each other (WatchWire), both ends on a computer over two pipes: pairing and its code,
# the proof of the key, sealed frames, and what becomes of bytes that were changed, repeated, sent back or cut off.
#   tools/watch-wire-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/watch/java/dev/nithish/wren/WatchWire.java tools/WatchWireTest.java
java -cp "$out" dev.nithish.wren.WatchWireTest
